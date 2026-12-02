package com.watchit.exception;

public class AuthorizationException extends WatchItException {
    private static final long serialVersionUID = 1L;

    public AuthorizationException(String message) {
        super(message);
    }
}
