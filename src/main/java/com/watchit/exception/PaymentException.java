package com.watchit.exception;

public class PaymentException extends WatchItException {
    private static final long serialVersionUID = 1L;

    public PaymentException(String message) {
        super(message);
    }
}
