package com.payment.payments.shop.service;

import com.payment.payments.shop.client.GatewayClient;
import com.payment.payments.shop.entity.OrderStatus;
import com.payment.payments.shop.entity.Product;
import com.payment.payments.shop.entity.ShopOrder;
import com.payment.payments.shop.repository.ProductRepository;
import com.payment.payments.shop.repository.ShopOrderRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class ShopService {

    public record OrderView(Long orderId, long amount, String status) {}

    private final ProductRepository products;
    private final ShopOrderRepository orders;
    private final GatewayClient gateway;
    private final String gatewayBaseUrl;
    private final String publicUrl;

    public ShopService(ProductRepository products, ShopOrderRepository orders,
                       GatewayClient gateway, @Value("${shop.gateway-base-url}") String gatewayBaseUrl,
                       @Value("${shop.public-url}") String publicUrl) {
        this.products = products;
        this.orders = orders;
        this.gateway = gateway;
        this.gatewayBaseUrl = gatewayBaseUrl;
        this.publicUrl = publicUrl;
    }

    public Product mainProduct() {
        return products.findAll().stream().findFirst().orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "No products"));
    }

    public String buy(long productId) {
        Product product = products.findById(productId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));

        ShopOrder order = new ShopOrder();
        order.setStatus(OrderStatus.NEW);
        order.setTotalAmount(product.getPrice());
        order = orders.save(order);

        GatewayClient.PaymentView payment = gateway.createPayment(
                new GatewayClient.CreateRequest(
                        String.valueOf(order.getId()), order.getTotalAmount(), publicUrl + "/shop/thanks"),
                "order-" + order.getId());

        order.setGatewayPaymentId(payment.paymentId());
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        orders.save(order);
        return gatewayBaseUrl + payment.payUrl();
    }

    public OrderView result(UUID paymentId) {
        ShopOrder order = orders.findByGatewayPaymentId(paymentId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));

        GatewayClient.PaymentView payment = gateway.getPayment(paymentId);

        if ("SUCCEEDED".equals(payment.status()) && order.getStatus() != OrderStatus.PAID) {
            order.setStatus(OrderStatus.PAID);
            orders.save(order);
        } else if ("FAILED".equals(payment.status()) && order.getStatus() == OrderStatus.PENDING_PAYMENT) {
            order.setStatus(OrderStatus.CANCELED);
            orders.save(order);
        }
        return new OrderView(order.getId(), order.getTotalAmount(), payment.status());
    }
}
