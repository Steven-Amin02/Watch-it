package com.watchit.repository.json;

import com.watchit.domain.model.PaymentTransaction;
import com.watchit.repository.PaymentRepository;

import java.nio.file.Path;
import java.util.List;

public final class JsonPaymentRepository extends AbstractJsonRepository<PaymentTransaction, String> implements PaymentRepository {

    public JsonPaymentRepository(Path filePath) {
        super(filePath, PaymentTransaction.class, PaymentTransaction::id);
    }

    @Override
    public synchronized List<PaymentTransaction> findByUserId(String userId) {
        if (userId == null || userId.isBlank()) {
            return List.of();
        }
        return findAll().stream()
                .filter(p -> p.userId().equals(userId))
                .toList();
    }
}
