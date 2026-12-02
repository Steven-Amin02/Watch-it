package com.watchit.service;

import com.watchit.domain.model.CardBrand;
import com.watchit.domain.model.PaymentCard;
import com.watchit.domain.model.PaymentStatus;
import com.watchit.domain.model.PaymentTransaction;
import com.watchit.domain.model.PlanTier;
import com.watchit.domain.validation.Validators;
import com.watchit.exception.PaymentException;
import com.watchit.exception.ValidationException;
import com.watchit.repository.PaymentRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;

/**
 * Validates and processes card payments, persisting masked receipts without ever storing CVV or full PAN.
 */
public final class PaymentService {
    private final PaymentRepository paymentRepository;
    private final IdGenerator idGenerator;
    private final Clock clock;

    public PaymentService(PaymentRepository paymentRepository, IdGenerator idGenerator, Clock clock) {
        this.paymentRepository = Objects.requireNonNull(paymentRepository);
        this.idGenerator = Objects.requireNonNull(idGenerator);
        this.clock = Objects.requireNonNull(clock);
    }

    public PaymentTransaction processCardPayment(
            String userId,
            PlanTier planTier,
            double amount,
            PaymentCard card,
            String description
    ) {
        Validators.requireNonBlank(userId, "User ID");
        Objects.requireNonNull(planTier, "Plan tier cannot be null");
        Validators.validatePositive(amount, "Payment amount");
        if (card == null) {
            throw new PaymentException("Payment card details are required.");
        }

        CardBrand brand = null;
        String masked = card.maskedNumber();
        try {
            brand = Validators.detectAndValidateCardNumber(card.rawCardNumber());
            Validators.validateCvv(card.cvv());
            Validators.validateCardExpiry(card.expiry(), YearMonth.now(clock));
        } catch (ValidationException ex) {
            PaymentTransaction failed = new PaymentTransaction(
                    idGenerator.nextId("PAY", paymentRepository::existsById),
                    userId,
                    planTier,
                    amount,
                    brand,
                    masked,
                    PaymentStatus.FAILED,
                    description + " (Failed: " + ex.getMessage() + ")",
                    LocalDateTime.now(clock)
            );
            paymentRepository.save(failed);
            throw new PaymentException("Payment declined: " + ex.getMessage());
        }

        PaymentTransaction completed = new PaymentTransaction(
                idGenerator.nextId("PAY", paymentRepository::existsById),
                userId,
                planTier,
                amount,
                brand,
                masked,
                PaymentStatus.COMPLETED,
                description,
                LocalDateTime.now(clock)
        );
        return paymentRepository.save(completed);
    }

    public List<PaymentTransaction> getTransactionsForUser(String userId) {
        return paymentRepository.findByUserId(userId);
    }

    public List<PaymentTransaction> getAllTransactions() {
        return paymentRepository.findAll();
    }
}
