package com.watchit.exception;

/**
 * Base runtime exception for all domain and application errors in WatchIt.
 */
public class WatchItException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public WatchItException(String message) {
        super(message);
    }

    public WatchItException(String message, Throwable cause) {
        super(message, cause);
    }
}
