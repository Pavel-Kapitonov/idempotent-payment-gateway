package com.payment.payments.acquirer.service;

import com.payment.payments.acquirer.dto.AuthorizeRequest;
import com.payment.payments.acquirer.dto.AuthorizeResponse;
import com.payment.payments.acquirer.entity.BankBehavior;
import com.payment.payments.acquirer.entity.Operation;
import com.payment.payments.acquirer.entity.OperationStatus;
import com.payment.payments.acquirer.entity.TestCard;
import com.payment.payments.acquirer.repository.OperationRepository;
import com.payment.payments.acquirer.repository.TestCardRepository;
import com.payment.payments.acquirer.service.CardHasher;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;


import java.time.YearMonth;
import java.util.Optional;
import java.util.UUID;
import java.util.Objects;

@Service
public class AcquirerService {
    public static final long TIMEOUT_DELAY_MS = 30_000;
    public static final long SLOW_DELAY_MS = 5_000;

    public record Outcome(AuthorizeResponse response, long delayMs) {
    }

    private final TestCardRepository cards;
    private final OperationRepository operations;
    private final CardHasher hasher;

    public AcquirerService(TestCardRepository cards, OperationRepository operations, CardHasher hasher) {
        this.cards = cards;
        this.operations = operations;
        this.hasher = hasher;
    }

    @Transactional
    public Outcome authorize(AuthorizeRequest req) {
        Optional<Operation> existing = operations.findByGatewayTransactionId(req.transactionId());
        if (existing.isPresent()) {
            Operation old = existing.get();
            Long cardId = cards.findByPanHash(hasher.hashPan(req.pan()))
                    .map(TestCard::getId)
                    .orElse(null);
            boolean sameRequest = Objects.equals(old.getCardId(), cardId)
                    && old.getAmount() == req.amount();
            if (!sameRequest) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "transactionId was already used with a different request");
            }
            return new Outcome(toResponse(old), 0);
        }

        TestCard card = cards.findByPanHash(hasher.hashPan(req.pan())).orElse(null);

        OperationStatus status;
        String errorCode = null;
        long delay = 0;

        if (card == null) {
            status = OperationStatus.DECLINED;
            errorCode = "CARD_NOT_FOUND";
        } else if (!detailsMatch(card, req)) {
            status = OperationStatus.DECLINED;
            errorCode = "INVALID_CARD_DATA";
        } else if (isExpired(card)) {
            status = OperationStatus.DECLINED;
            errorCode = "CARD_EXPIRED";
        } else if (card.getBehavior() == BankBehavior.DECLINE) {
            status = OperationStatus.DECLINED;
            errorCode = "CARD_DECLINED";
        } else if (cards.debit(card.getId(), req.amount()) == 0) {
            status = OperationStatus.DECLINED;
            errorCode = "INSUFFICIENT_BALANCE";
        } else {
            status = OperationStatus.APPROVED;
            delay = switch (card.getBehavior()) {
                case TIMEOUT -> TIMEOUT_DELAY_MS;
                case SLOW -> SLOW_DELAY_MS;
                default -> 0;
            };
        }

        Operation op = new Operation();
        op.setGatewayTransactionId(req.transactionId());
        op.setCardId(card == null ? null : card.getId());
        op.setAmount(req.amount());
        op.setStatus(status);
        op.setErrorCode(errorCode);
        Operation saved =  operations.saveAndFlush(op);

        return new Outcome(toResponse(saved), delay);
    }

    @Transactional(readOnly = true)
    public Optional<AuthorizeResponse> find(UUID gatewayTransactionId) {
        return operations.findByGatewayTransactionId(gatewayTransactionId)
                .map(this::toResponse);
    }

    private AuthorizeResponse toResponse(Operation op) {
        return new AuthorizeResponse(op.getStatus().name(), op.getId(), op.getErrorCode());
    }

    private boolean detailsMatch(TestCard card, AuthorizeRequest req) {
        return card.getExpMonth() == req.expMonth()
                && card.getExpYear() == req.expYear()
                && card.getCvvHash().equals(hasher.hashCvv(req.pan(), req.cvv()));
    }

    private boolean isExpired(TestCard card) {
        return YearMonth.of(card.getExpYear(), card.getExpMonth()).isBefore(YearMonth.now());
    }
}
