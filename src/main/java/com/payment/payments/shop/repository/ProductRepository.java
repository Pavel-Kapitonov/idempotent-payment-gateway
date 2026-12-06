package com.payment.payments.shop.repository;

import com.payment.payments.shop.entity.Product;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
}
