package com.payment.payments.gateway;

import com.payment.payments.gateway.entity.Merchant;
import com.payment.payments.gateway.repository.MerchantRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class DebugController {
    private final MerchantRepository merchantRepository;

    public DebugController(MerchantRepository merchantRepository) {
        this.merchantRepository = merchantRepository;
    }

    @GetMapping("/debug/merchants")
    public List<String> merchants() {
        return merchantRepository.findAll().stream()
                .map(Merchant::getName)
                .toList();
    }
    @GetMapping("/debug/merchants/count")
    public long count() {
        return merchantRepository.count();
    }
}
