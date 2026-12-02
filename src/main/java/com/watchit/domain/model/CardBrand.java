package com.watchit.domain.model;

import java.util.Optional;

public enum CardBrand {
    VISA("Visa"),
    MASTERCARD("Mastercard");

    private final String displayName;

    CardBrand(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static Optional<CardBrand> fromCardNumber(String digits) {
        if (digits == null || digits.length() < 4) {
            return Optional.empty();
        }
        if (digits.startsWith("4")) {
            return Optional.of(VISA);
        }
        int prefix2 = Integer.parseInt(digits.substring(0, 2));
        int prefix4 = Integer.parseInt(digits.substring(0, 4));
        if ((prefix2 >= 51 && prefix2 <= 55) || (prefix4 >= 2221 && prefix4 <= 2720)) {
            return Optional.of(MASTERCARD);
        }
        return Optional.empty();
    }
}
