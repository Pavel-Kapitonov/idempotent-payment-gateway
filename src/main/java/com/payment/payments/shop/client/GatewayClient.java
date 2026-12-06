package com.payment.payments.shop.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.UUID;

@Component
public class GatewayClient {
    public record CreateRequest(String orderId, long amount, String returnUrl) {}
    public record PaymentView(UUID paymentId, String orderId, long amount,
                              String status, String payUrl) {}

    private final RestClient client;

    public GatewayClient(@Value("${shop.gateway-base-url}") String baseUrl,
                         @Value("${shop.api-key}") String apiKey) {
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(2))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.client = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .defaultHeader("X-Api-Key", apiKey)
                .build();
    }

    public PaymentView createPayment(CreateRequest request, String idempotencyKey) {
        return client.post()
                .uri("/api/v1/payments")
                .header("Idempotency-Key", idempotencyKey)
                .body(request)
                .retrieve()
                .body(PaymentView.class);
    }

    public PaymentView getPayment(UUID paymentId) {
        return client.get()
                .uri("/api/v1/payments/{id}", paymentId)
                .retrieve()
                .body(PaymentView.class);
    }
}
