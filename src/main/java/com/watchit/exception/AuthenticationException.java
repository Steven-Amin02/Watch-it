package com.watchit.exception;

public class AuthenticationException extends WatchItException {
    private static final long serialVersionUID = 1L;

    public AuthenticationException(String message) {
        super(message);
    }
}
