package com.payment.payments;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
class PaymentFlowTests {

    private static final String API_KEY = "sk_test_demo_key_123";
    private static final String OTHER_KEY = "sk_test_other_merchant";
    private static final String CARD_OK = "4242424242424242";
    private static final String CARD_TIMEOUT = "4000000000000028";
    private static final Pattern PAYMENT_ID = Pattern.compile("\"paymentId\"\\s*:\\s*\"([0-9a-f-]+)\"");

    @Value("${local.server.port}")
    int port;

    @Autowired
    JdbcClient jdbc;

    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1).build();

    // ============ Тест 6: параллельные нажатия «Оплатить» ============
    @Test
    void parallelPayClicksCallBankOnlyOnce() throws Exception {
        long amount = 100;
        String id = newPayment(amount);
        long before = balance("4242");

        List<HttpResponse<String>> responses = runParallel(10, () -> pay(id, CARD_OK));

        for (HttpResponse<String> r : responses) {
            assertTrue(r.statusCode() == 302 || r.statusCode() == 200,
                    "неожиданный код: " + r.statusCode());
        }
        assertEquals("SUCCEEDED", paymentStatus(id));
        assertEquals(1, attempts(id), "должна быть ровно одна попытка списания");
        assertEquals(1, bankOperations(id), "банк должен получить ровно один запрос");
        assertEquals(amount, before - balance("4242"), "деньги должны списаться один раз");
    }

    // ============ Тест 7: таймаут банка и сверка ============
    @Test
    void timedOutBankIsResolvedByReconciliationWithoutSecondDebit() throws Exception {
        long amount = 100;
        String id = newPayment(amount);
        long before = balance("0028");

        HttpResponse<String> r = pay(id, CARD_TIMEOUT);
        assertEquals(302, r.statusCode());
        assertEquals("PENDING", paymentStatus(id), "ответа банка нет, платёж остаётся в обработке");
        assertEquals(amount, before - balance("0028"), "банк уже списал деньги");

        waitForStatus(id, "SUCCEEDED", 60);

        assertEquals("SUCCESS", attemptStatus(id));
        assertEquals(1, attempts(id));
        assertEquals(1, bankOperations(id));
        assertEquals(amount, before - balance("0028"), "второго списания быть не должно");
    }

    // ============ Тест 8: неверный API-ключ ============
    @Test
    void wrongApiKeyReturns401() throws Exception {
        HttpResponse<String> r = createPayment("wrong", "k-" + UUID.randomUUID(), "o-" + UUID.randomUUID(), 100);
        assertEquals(401, r.statusCode(), r.body());
    }

    // ============ Тест 9: нет ключа идемпотентности ============
    @Test
    void missingIdempotencyKeyReturns400() throws Exception {
        HttpResponse<String> r = createPayment(API_KEY, null, "o-" + UUID.randomUUID(), 100);
        assertEquals(400, r.statusCode(), r.body());
    }

    // ============ Тест 10: один заказ, другой ключ ============
    @Test
    void sameOrderWithAnotherKeyReturns409() throws Exception {
        String order = "o-" + UUID.randomUUID();

        assertEquals(201, createPayment(API_KEY, "k-" + UUID.randomUUID(), order, 100).statusCode());
        HttpResponse<String> second = createPayment(API_KEY, "k-" + UUID.randomUUID(), order, 100);

        assertEquals(409, second.statusCode(), second.body());
        assertEquals(1, jdbc.sql("SELECT count(*) FROM gateway.payment WHERE merchant_order_id = :o")
                .param("o", order).query(Long.class).single());
    }


    // ===================== вспомогательные методы =====================

    private String base() {
        return "http://localhost:" + port;
    }

    /** Если idemKey равен null, заголовок Idempotency-Key не отправляется. */
    private HttpResponse<String> createPayment(String apiKey, String idemKey, String orderId, long amount)
            throws Exception {
        String body = """
                {"orderId":"%s","amount":%d,"returnUrl":"http://localhost/ping"}"""
                .formatted(orderId, amount);
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base() + "/api/v1/payments"))
                .header("Content-Type", "application/json")
                .header("X-Api-Key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (idemKey != null) {
            b.header("Idempotency-Key", idemKey);
        }
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String newPayment(long amount) throws Exception {
        HttpResponse<String> r = createPayment(API_KEY, "k-" + UUID.randomUUID(), "o-" + UUID.randomUUID(), amount);
        assertEquals(201, r.statusCode(), r.body());
        Matcher m = PAYMENT_ID.matcher(r.body());
        assertTrue(m.find(), "в ответе нет paymentId: " + r.body());
        return m.group(1);
    }

    private HttpResponse<String> getPayment(String apiKey, String id) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(base() + "/api/v1/payments/" + id))
                .header("X-Api-Key", apiKey).GET().build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> pay(String id, String pan) throws Exception {
        String form = "pan=%s&expMonth=12&expYear=2030&cvv=123".formatted(pan);
        HttpRequest request = HttpRequest.newBuilder(URI.create(base() + "/pay/" + id))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String paymentStatus(String id) {
        return jdbc.sql("SELECT status FROM gateway.payment WHERE payment_id = :p")
                .param("p", UUID.fromString(id)).query(String.class).single();
    }

    private String attemptStatus(String id) {
        return jdbc.sql("SELECT status FROM gateway.payment_transaction WHERE payment_id = :p")
                .param("p", UUID.fromString(id)).query(String.class).single();
    }

    private long attempts(String id) {
        return jdbc.sql("SELECT count(*) FROM gateway.payment_transaction WHERE payment_id = :p")
                .param("p", UUID.fromString(id)).query(Long.class).single();
    }

    private long bankOperations(String id) {
        return jdbc.sql("""
                SELECT count(*) FROM acquirer.operation o
                JOIN gateway.payment_transaction t ON t.transaction_id = o.gateway_transaction_id
                WHERE t.payment_id = :p""")
                .param("p", UUID.fromString(id)).query(Long.class).single();
    }

    private long balance(String last4) {
        return jdbc.sql("SELECT balance FROM acquirer.test_card WHERE last4 = :l")
                .param("l", last4).query(Long.class).single();
    }

    private void waitForStatus(String id, String expected, int seconds) throws InterruptedException {
        for (int i = 0; i < seconds; i++) {
            if (expected.equals(paymentStatus(id))) {
                return;
            }
            Thread.sleep(1000);
        }
        fail("Платёж не перешёл в статус " + expected + ", сейчас: " + paymentStatus(id));
    }

    private <T> List<T> runParallel(int n, Callable<T> task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch ready = new CountDownLatch(n);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<T>> futures = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                return task.call();
            }));
        }
        ready.await();
        go.countDown();
        List<T> results = new ArrayList<>();
        for (Future<T> f : futures) {
            results.add(f.get(60, TimeUnit.SECONDS));
        }
        pool.shutdown();
        return results;
    }
}