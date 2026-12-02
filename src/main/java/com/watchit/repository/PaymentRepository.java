package com.watchit.repository;

import com.watchit.domain.model.PaymentTransaction;

import java.util.List;

public interface PaymentRepository extends Repository<PaymentTransaction, String> {
    List<PaymentTransaction> findByUserId(String userId);
}
