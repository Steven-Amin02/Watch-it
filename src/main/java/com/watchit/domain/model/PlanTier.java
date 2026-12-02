package com.watchit.domain.model;

import java.util.Arrays;
import java.util.Optional;

public enum PlanTier {
    NONE("Non-plan"),
    BASIC("Basic"),
    STANDARD("Standard"),
    PREMIUM("Premium");

    private final String displayName;

    PlanTier(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isPaidPlan() {
        return this != NONE;
    }

    public static Optional<PlanTier> fromString(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        String normalized = value.trim();
        return Arrays.stream(values())
                .filter(tier -> tier.name().equalsIgnoreCase(normalized)
                        || tier.displayName.equalsIgnoreCase(normalized))
                .findFirst();
    }
}
