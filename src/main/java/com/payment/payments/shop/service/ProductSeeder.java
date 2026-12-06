package com.payment.payments.shop.service;

import com.payment.payments.shop.repository.ProductRepository;
import com.payment.payments.shop.entity.Product;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class ProductSeeder implements ApplicationRunner {

    private final ProductRepository products;

    public ProductSeeder(ProductRepository products) {
        this.products = products;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (products.count() == 0) {
            Product p = new Product();
            p.setName("Зимняя куртка");
            p.setPrice(210_400);
            p.setStock(100);
            products.save(p);
        }
    }
}
