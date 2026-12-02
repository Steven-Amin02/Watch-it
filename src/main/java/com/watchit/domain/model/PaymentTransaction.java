package com.watchit.domain.model;

import com.watchit.domain.validation.Validators;

import java.time.LocalDateTime;

/**
 * Persisted payment transaction receipt. Only stores masked card details (PCI-conscious design).
 */
public record PaymentTransaction(
        String id,
        String userId,
        PlanTier planTier,
        double amount,
        CardBrand cardBrand,
        String maskedCardNumber,
        PaymentStatus status,
        String description,
        LocalDateTime processedAt
) {
    public PaymentTransaction {
        id = Validators.requireNonBlank(id, "Payment ID");
        userId = Validators.requireNonBlank(userId, "User ID");
        if (planTier == null) {
            throw new IllegalArgumentException("Plan tier cannot be null.");
        }
        Validators.validateNonNegative(amount, "Payment amount");
        if (status == null) {
            throw new IllegalArgumentException("Payment status cannot be null.");
        }
        if (processedAt == null) {
            throw new IllegalArgumentException("Processed timestamp cannot be null.");
        }
        maskedCardNumber = maskedCardNumber == null ? "" : maskedCardNumber;
        description = description == null ? "" : description;
    }
}
