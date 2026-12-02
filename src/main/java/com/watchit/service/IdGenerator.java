package com.watchit.service;

import java.util.Locale;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Generates collision-resistant, human-readable prefixed identifiers (e.g., U-A1B2C3D4).
 */
public final class IdGenerator {

    public String nextId(String prefix) {
        return nextId(prefix, id -> false);
    }

    public String nextId(String prefix, Predicate<String> alreadyExists) {
        if (prefix == null || prefix.isBlank()) {
            throw new IllegalArgumentException("Prefix cannot be null or blank.");
        }
        String cleanPrefix = prefix.trim().toUpperCase(Locale.ROOT);
        String candidate;
        do {
            String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
            candidate = cleanPrefix + "-" + suffix;
        } while (alreadyExists != null && alreadyExists.test(candidate));
        return candidate;
    }
}
