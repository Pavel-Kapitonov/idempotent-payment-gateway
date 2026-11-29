package com.payment.payments.acquirer.controller;

import com.payment.payments.acquirer.dto.AuthorizeRequest;
import com.payment.payments.acquirer.dto.AuthorizeResponse;
import com.payment.payments.acquirer.service.AcquirerService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/bank")
public class AcquirerController {
    private final AcquirerService service;

    public AcquirerController(AcquirerService service) {
        this.service = service;
    }

    @PostMapping("/authorize")
    public AuthorizeResponse authorize(@Valid @RequestBody AuthorizeRequest request)
            throws InterruptedException {
        AcquirerService.Outcome outcome;
        try {
            outcome = service.authorize(request);
        } catch (DataIntegrityViolationException e) {
            return service.find(request.transactionId()).orElseThrow(() -> e);
        }

        if (outcome.delayMs() > 0) {
            Thread.sleep(outcome.delayMs());
        }
        return outcome.response();
    }

    @GetMapping("/operations/{transactionId}")
    public AuthorizeResponse operation(@PathVariable UUID transactionId) {
        return service.find(transactionId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Operation not found"));
    }
}
