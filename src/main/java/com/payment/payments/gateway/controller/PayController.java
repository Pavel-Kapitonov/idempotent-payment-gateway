package com.payment.payments.gateway.controller;

import com.payment.payments.gateway.dto.CardForm;
import com.payment.payments.gateway.entity.Payment;
import com.payment.payments.gateway.entity.PaymentStatus;
import com.payment.payments.gateway.service.PayService;

import org.apache.coyote.Response;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.UUID;

@Controller
@RequestMapping("/pay/{id}")
public class PayController {

    private final PayService payService;

    public PayController(PayService payService) {
        this.payService = payService;
    }

    @GetMapping
    public String page(@PathVariable UUID id, Model model) {
        Payment p = payService.getPayment(id);
        if (p.getStatus() != PaymentStatus.CREATED) {
            return "redirect:" + backUrl(p.getReturnUrl(), id);
        }
        return render(model, p, null);
    }

    @PostMapping
    public String pay(@PathVariable UUID id, @ModelAttribute CardForm form, Model model) {
        Payment p = payService.getPayment(id);
        if (p.getStatus() != PaymentStatus.CREATED) {
            return "redirect:" + backUrl(p.getReturnUrl(), id);
        }
        String problem = form.problem();
        if (problem != null) {
            return render(model, p, problem);
        }
        try {
            PayService.PayResult result = payService.pay(id, form);
            return "redirect:" + backUrl(result.returnUrl(), id);
        } catch (ResponseStatusException e) {
            if (e.getStatusCode().value() == 409) {
                return render(model, p, "Платёж уже обрабатывается. Обновите страницу.");
            }
            throw e;
        }
    }

    private static String backUrl(String returnUrl, UUID id) {
        return UriComponentsBuilder.fromUriString(returnUrl)
                .queryParam("paymentId", id).build().toUriString();
    }

    private String render(Model model, Payment p, String error) {
        model.addAttribute("paymentId", p.getPaymentId());
        model.addAttribute("amount", rub(p.getAmount()));
        model.addAttribute("error", error);
        return "pay";
    }

    private static String rub(long kopecks) {
        return kopecks % 100 == 0
                ? (kopecks / 100) + " ₽"
                : String.format("%d,%02d ₽", kopecks / 100, kopecks % 100);
    }
}
