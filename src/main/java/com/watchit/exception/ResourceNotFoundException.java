package com.watchit.exception;

public class ResourceNotFoundException extends WatchItException {
    private static final long serialVersionUID = 1L;

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
