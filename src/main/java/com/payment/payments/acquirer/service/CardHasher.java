package com.payment.payments.acquirer.service;

import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import java.util.HexFormat;

@Component
public class CardHasher {
    private final String pepper;

    public CardHasher(@Value("${acquirer.pepper}") String pepper) {
        this.pepper = pepper;
    }

    public String hashPan(String pan) {
        return sha256(pepper + ":" + pan);
    }

    public String hashCvv(String pan, String cvv) {
        return sha256(pepper + ":" + pan + ":" + cvv);
    }

    private static String sha256(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
