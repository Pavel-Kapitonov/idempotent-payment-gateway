package com.payment.payments.shop.controller;

import com.payment.payments.shop.entity.Product;
import com.payment.payments.shop.service.ShopService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClientException;

import java.util.UUID;

@Controller
@RequestMapping("/shop")
public class ShopController {

    private final ShopService shop;

    public ShopController(ShopService shop) {
        this.shop = shop;
    }

    @GetMapping
    public String page(Model model) {
        Product p = shop.mainProduct();
        model.addAttribute("productId", p.getId());
        model.addAttribute("name", p.getName());
        model.addAttribute("price", rub(p.getPrice()));
        return "shop";
    }

    @PostMapping("/buy")
    public String buy(@RequestParam long productId) {
        try {
            return "redirect:" + shop.buy(productId);
        } catch (RestClientException e) {
            return "redirect:/shop?error";
        }
    }

    @GetMapping("/thanks")
    public String thanks(@RequestParam UUID paymentId, Model model) {
        ShopService.OrderView view = shop.result(paymentId);
        model.addAttribute("orderId", view.orderId());
        model.addAttribute("amount", rub(view.amount()));
        model.addAttribute("status", view.status());
        return "result";
    }

    private static String rub(long kopecks) {
        return kopecks % 100 == 0
                ? (kopecks / 100) + " ₽"
                : String.format("%d,%02d ₽", kopecks / 100, kopecks % 100);
    }
}
