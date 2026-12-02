package com.watchit.exception;

public class DuplicateResourceException extends WatchItException {
    private static final long serialVersionUID = 1L;

    public DuplicateResourceException(String message) {
        super(message);
    }
}
