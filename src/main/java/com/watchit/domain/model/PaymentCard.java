package com.watchit.domain.model;

import com.watchit.domain.validation.Validators;

import java.time.YearMonth;

/**
 * Transient payment card input passed to PaymentService. Never persisted to disk.
 */
public record PaymentCard(
        String rawCardNumber,
        String cardHolderName,
        String cvv,
        YearMonth expiry
) {
    public PaymentCard {
        rawCardNumber = Validators.sanitizeCardNumber(rawCardNumber);
        cardHolderName = Validators.requireNonBlank(cardHolderName, "Cardholder name");
        cvv = Validators.requireNonBlank(cvv, "CVV");
    }

    public String maskedNumber() {
        return Validators.maskCardNumber(rawCardNumber);
    }

    @Override
    public String toString() {
        return "PaymentCard{holder='" + cardHolderName + "', card='" + maskedNumber() + "', expiry=" + expiry + "}";
    }
}
