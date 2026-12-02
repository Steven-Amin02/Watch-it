package com.watchit.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Pbkdf2PasswordHasherTest {

    private final Pbkdf2PasswordHasher hasher = new Pbkdf2PasswordHasher(10_000);

    @Test
    void hashProducesSaltedDistinctOutputsAndVerifiesCorrectPassword() {
        String h1 = hasher.hash("Secret@123");
        String h2 = hasher.hash("Secret@123");

        assertNotEquals(h1, h2, "Each hash should use a fresh random salt");
        assertTrue(h1.startsWith("pbkdf2_sha256$10000$"));
        assertTrue(hasher.verify("Secret@123", h1));
        assertTrue(hasher.verify("Secret@123", h2));
        assertFalse(hasher.verify("Wrong@123", h1));
    }

    @Test
    void verifyRejectsMalformedOrTamperedHashes() {
        String validHash = hasher.hash("Admin@2026");
        assertFalse(hasher.verify("Admin@2026", validHash + "tampered"));
        assertFalse(hasher.verify("Admin@2026", "plaintext"));
        assertFalse(hasher.verify(null, validHash));
        assertFalse(hasher.verify("Admin@2026", null));
    }
}
