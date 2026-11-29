package com.payment.payments.acquirer.service;

import com.payment.payments.acquirer.entity.BankBehavior;
import com.payment.payments.acquirer.entity.TestCard;
import com.payment.payments.acquirer.repository.TestCardRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class TestCardSeeder implements ApplicationRunner {

    private final TestCardRepository cards;
    private final CardHasher hasher;

    public TestCardSeeder(TestCardRepository cards, CardHasher hasher) {
        this.cards = cards;
        this.hasher = hasher;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (cards.count() > 0) {
            return;
        }
        add("4242424242424242", 12, 2030, "123", "IVAN IVANOV",       100_000, BankBehavior.NORMAL);
        add("4000000000000002", 12, 2030, "123", "PETR PETROV",           100, BankBehavior.NORMAL);
        add("4000000000000010", 12, 2030, "123", "ANNA SIDOROVA",     100_000, BankBehavior.DECLINE);
        add("4000000000000028", 12, 2030, "123", "OLEG SMIRNOV",      100_000, BankBehavior.TIMEOUT);
        add("4000000000000036", 12, 2030, "123", "MARIA KUZNETSOVA",  100_000, BankBehavior.SLOW);
        add("4000000000000044",  1, 2020, "123", "EXPIRED CARD",      100_000, BankBehavior.NORMAL);
    }

    private void add(String pan, int month, int year, String cvv,
                     String holder, long balanceRub, BankBehavior behavior) {
        TestCard card = new TestCard();
        card.setPanHash(hasher.hashPan(pan));
        card.setLast4(pan.substring(pan.length() - 4));
        card.setExpMonth((short) month);
        card.setExpYear((short) year);
        card.setCvvHash(hasher.hashCvv(pan, cvv));
        card.setHolderName(holder);
        card.setBalance(balanceRub * 100);
        card.setBehavior(behavior);
        cards.save(card);
    }
}
