package com.watchit.exception;

public class StorageException extends WatchItException {
    private static final long serialVersionUID = 1L;

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
