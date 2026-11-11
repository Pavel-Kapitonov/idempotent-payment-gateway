package com.payment.payments.gateway.repository;

import com.payment.payments.gateway.entity.Merchant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface MerchantRepository extends JpaRepository<Merchant, UUID> {
    Optional<Merchant> findByApiHashKey(String apiHashKey);
}
