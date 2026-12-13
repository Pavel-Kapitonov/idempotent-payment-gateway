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
class IdempotencyTests {

    private static final String API_KEY = "sk_test_demo_key_123";
    private static final Pattern PAYMENT_ID = Pattern.compile("\"paymentId\"\\s*:\\s*\"([0-9a-f-]+)\"");

    @Value("${local.server.port}")
    int port;

    @Autowired
    JdbcClient jdbc;

    private final HttpClient http = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1).build();

    // ===================== Тест 1: обычное создание платежа =====================
    @Test
    void createPaymentReturns201AndStoresOnePayment() throws Exception {
        String order = "o-" + UUID.randomUUID();

        HttpResponse<String> r = createPayment("k-" + UUID.randomUUID(), order, 22000);

        assertEquals(201, r.statusCode(), r.body());
        assertTrue(r.body().contains("\"status\":\"CREATED\""), r.body());
        assertEquals(1, countPayments(order));
    }

    // ===================== Тест 2: повтор с тем же ключом =====================
    @Test
    void repeatedRequestWithSameKeyReturnsSameResponse() throws Exception {
        String key = "k-" + UUID.randomUUID();
        String order = "o-" + UUID.randomUUID();

        HttpResponse<String> first = createPayment(key, order, 22000);
        HttpResponse<String> second = createPayment(key, order, 22000);

        assertEquals(201, first.statusCode());
        assertEquals(201, second.statusCode());
        assertEquals(paymentId(first), paymentId(second), "повтор должен вернуть тот же платёж");
        assertTrue(first.headers().firstValue("Idempotent-Replayed").isEmpty());
        assertTrue(second.headers().firstValue("Idempotent-Replayed").isPresent());
        assertEquals(1, countPayments(order), "дубль платежа не должен создаваться");
    }

    // ===================== Тест 3: тот же ключ, другие данные =====================
    @Test
    void sameKeyWithDifferentBodyIsRejectedWith422() throws Exception {
        String key = "k-" + UUID.randomUUID();
        String order = "o-" + UUID.randomUUID();

        assertEquals(201, createPayment(key, order, 22000).statusCode());
        HttpResponse<String> second = createPayment(key, order, 5000);

        assertEquals(422, second.statusCode(), second.body());
        assertEquals(1, countPayments(order));
    }

    // ===================== Тест 4: 50 параллельных запросов в шлюз =====================
    @Test
    void fiftyParallelRequestsWithSameKeyCreateExactlyOnePayment() throws Exception {
        String key = "k-" + UUID.randomUUID();
        String order = "o-" + UUID.randomUUID();

        List<HttpResponse<String>> responses = runParallel(50, () -> createPayment(key, order, 22000));

        Set<String> ids = new HashSet<>();
        for (HttpResponse<String> r : responses) {
            assertTrue(r.statusCode() == 201 || r.statusCode() == 409, "неожиданный код: " + r.statusCode() + " " + r.body());
            if (r.statusCode() == 201) {
                ids.add(paymentId(r));
            }
        }
        assertFalse(ids.isEmpty(), "хотя бы один запрос должен завершиться успешно");
        assertEquals(1, ids.size(), "все успешные ответы должны указывать на один платёж");
        assertEquals(1, countPayments(order), "в базе должен быть ровно один платёж");
    }

    // ===================== Тест 5: 50 параллельных запросов в банк =====================
    @Test
    void fiftyParallelBankRequestsWithSameTransactionIdDebitOnlyOnce() throws Exception {
        UUID transactionId = UUID.randomUUID();
        long amount = 100;
        long before = cardBalance();

        List<HttpResponse<String>> responses = runParallel(50, () -> authorize(transactionId, amount));

        for (HttpResponse<String> r : responses) {
            assertEquals(200, r.statusCode(), r.body());
            assertTrue(r.body().contains("APPROVED"), r.body());
        }
        assertEquals(amount, before - cardBalance(), "деньги должны списаться ровно один раз");
        long operations = jdbc.sql("SELECT count(*) FROM acquirer.operation WHERE gateway_transaction_id = :id")
                .param("id", transactionId).query(Long.class).single();
        assertEquals(1, operations, "в журнале банка должна быть одна операция");
    }

    // ===================== вспомогательные методы =====================

    private HttpResponse<String> createPayment(String idemKey, String orderId, long amount) throws Exception {
        String body = """
                {"orderId":"%s","amount":%d,"returnUrl":"http://localhost/ping"}"""
                .formatted(orderId, amount);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/payments"))
                .header("Content-Type", "application/json")
                .header("X-Api-Key", API_KEY)
                .header("Idempotency-Key", idemKey)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> authorize(UUID transactionId, long amount) throws Exception {
        String body = """
                {"transactionId":"%s","pan":"4242424242424242","expMonth":12,"expYear":2030,"cvv":"123","amount":%d}"""
                .formatted(transactionId, amount);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/bank/authorize"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String paymentId(HttpResponse<String> response) {
        Matcher m = PAYMENT_ID.matcher(response.body());
        assertTrue(m.find(), "в ответе нет paymentId: " + response.body());
        return m.group(1);
    }

    private long countPayments(String orderId) {
        return jdbc.sql("SELECT count(*) FROM gateway.payment WHERE merchant_order_id = :o")
                .param("o", orderId).query(Long.class).single();
    }

    private long cardBalance() {
        return jdbc.sql("SELECT balance FROM acquirer.test_card WHERE last4 = '4242'")
                .query(Long.class).single();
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