package com.watchit.domain.model;

import com.watchit.domain.validation.Validators;

/**
 * Immutable language value object associated with movies.
 */
public record Language(String name, boolean original, String region) {

    public Language {
        name = Validators.requireNonBlank(name, "Language name");
        region = region == null ? "" : region.trim();
    }

    public String formatted() {
        StringBuilder sb = new StringBuilder(name);
        if (original) {
            sb.append(" (Original)");
        }
        if (!region.isEmpty()) {
            sb.append(" [").append(region).append("]");
        }
        return sb.toString();
    }
}
