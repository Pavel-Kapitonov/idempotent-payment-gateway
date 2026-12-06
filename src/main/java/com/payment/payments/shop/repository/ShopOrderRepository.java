package com.payment.payments.shop.repository;

import com.payment.payments.shop.entity.ShopOrder;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ShopOrderRepository extends JpaRepository<ShopOrder, Long> {
    Optional<ShopOrder> findByGatewayPaymentId(UUID gatewayPaymentId);
}
