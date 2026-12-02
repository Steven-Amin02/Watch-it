package com.watchit.security;

/**
 * Abstraction for one-way password hashing and verification.
 */
public interface PasswordHasher {
    String hash(String rawPassword);

    boolean verify(String rawPassword, String storedHash);
}
