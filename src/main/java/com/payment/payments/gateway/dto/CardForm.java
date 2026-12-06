package com.payment.payments.gateway.dto;

import com.payment.payments.gateway.util.LuhnValidator;

import java.time.YearMonth;

public record CardForm(String pan, Integer expMonth, Integer expYear, String cvv) {

    public String problem() {
        if (!LuhnValidator.isValid(pan)) {
            return "Неверный номер карты";
        }
        if (expMonth == null || expYear == null) {
            return "Заполните поле действительно до";
        }
        if (expMonth < 1 || expYear < 12 || YearMonth.of(expYear, expMonth).isBefore(YearMonth.now())) {
            return "Неверно действительно до";
        }
        if (cvv == null) {
            return "Заполните поле cvv";
        }
        if (!cvv.matches("\\d{3}")) {
            return "Неверный cvv";
        }
        return null;
    }

    @Override
    public String toString() {
        return "CardForm[masked]";
    }
}
