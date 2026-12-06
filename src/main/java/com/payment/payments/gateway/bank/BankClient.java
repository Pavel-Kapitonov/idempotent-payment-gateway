package com.payment.payments.gateway.bank;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;


@Slf4j
@Component
public class BankClient {
    public record AuthRequest(UUID transactionId, String pan, int expMonth,
                              int expYear, String cvv, long amount) {
        @Override
        public String toString() {
            return "AuthRequest[transactionId=" + transactionId + ", amount=" + amount + "]";
        }
    }

    public record AuthResponse(String status, UUID operationId, String errorCode) {}

    private final RestClient client;

    public BankClient(@Value("${bank.base-url}") String baseUrl) {
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(2))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    public Optional<AuthResponse> authorize(AuthRequest request) {
        try {
            return Optional.ofNullable(client.post()
                    .uri("/authorize")
                    .body(request)
                    .retrieve()
                    .body(AuthResponse.class));
        } catch (RestClientException e) {
            log.warn("Bank gave no answer for {}: {}", request, e.getMessage());
            return Optional.empty();
        }
    }
}
