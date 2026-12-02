package com.watchit.exception;

public class ValidationException extends WatchItException {
    private static final long serialVersionUID = 1L;

    public ValidationException(String message) {
        super(message);
    }
}
