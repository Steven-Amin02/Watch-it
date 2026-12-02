package com.watchit.domain.validation;

import com.watchit.domain.model.CardBrand;
import com.watchit.exception.ValidationException;

import java.net.URI;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.regex.Pattern;

/**
 * Centralized domain validation utilities ensuring invariants across models and services.
 */
public final class Validators {

    private static final Pattern NAME_PATTERN = Pattern.compile("^[a-zA-Z][a-zA-Z' -]{0,49}$");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9._-]{3,32}$");
    private static final Pattern USER_EMAIL_PATTERN = Pattern.compile("^[\\w.-]+@watchit\\.com$", Pattern.CASE_INSENSITIVE);
    private static final Pattern ADMIN_EMAIL_PATTERN = Pattern.compile("^[\\w.-]+@watchit\\.admin\\.com$", Pattern.CASE_INSENSITIVE);
    private static final Pattern UPPERCASE_PATTERN = Pattern.compile(".*[A-Z].*");
    private static final Pattern SPECIAL_CHAR_PATTERN = Pattern.compile(".*[@#$*!%^&+=_-].*");
    private static final Pattern DIGITS_ONLY = Pattern.compile("^\\d+$");

    private Validators() {
    }

    public static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(fieldName + " cannot be null or blank.");
        }
        return value.trim();
    }

    public static String validatePersonName(String value, String fieldName) {
        String trimmed = requireNonBlank(value, fieldName);
        if (!NAME_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException(fieldName + " must start with a letter and contain only letters, spaces, hyphens, or apostrophes.");
        }
        return trimmed;
    }

    public static String validateUsername(String username) {
        String trimmed = requireNonBlank(username, "Username");
        if (trimmed.contains(" ") || !USERNAME_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException("Username must be 3-32 characters without spaces (letters, digits, '.', '_', '-').");
        }
        return trimmed;
    }

    public static void validateRawPassword(String password) {
        if (password == null || password.length() < 8
                || !UPPERCASE_PATTERN.matcher(password).matches()
                || !SPECIAL_CHAR_PATTERN.matcher(password).matches()) {
            throw new ValidationException(
                    "Password must be at least 8 characters long, contain at least one uppercase letter, and one special character (e.g., @, #, $, *).");
        }
    }

    public static String validateUserEmail(String email) {
        String trimmed = requireNonBlank(email, "Email");
        if (!USER_EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException("User email must end with '@watchit.com'.");
        }
        return trimmed.toLowerCase();
    }

    public static String validateAdminEmail(String email) {
        String trimmed = requireNonBlank(email, "Email");
        if (!ADMIN_EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException("Admin email must end with '@watchit.admin.com'.");
        }
        return trimmed.toLowerCase();
    }

    public static boolean isAdminEmail(String email) {
        return email != null && ADMIN_EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    public static boolean isUserEmail(String email) {
        return email != null && USER_EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    public static void validateNotFutureDate(LocalDate date, LocalDate today, String fieldName) {
        if (date == null) {
            throw new ValidationException(fieldName + " cannot be null.");
        }
        if (date.isAfter(today)) {
            throw new ValidationException(fieldName + " cannot be in the future.");
        }
    }

    public static void validatePositive(double value, String fieldName) {
        if (Double.isNaN(value) || Double.isInfinite(value) || value <= 0) {
            throw new ValidationException(fieldName + " must be greater than 0.");
        }
    }

    public static void validateNonNegative(double value, String fieldName) {
        if (Double.isNaN(value) || Double.isInfinite(value) || value < 0) {
            throw new ValidationException(fieldName + " cannot be negative.");
        }
    }

    public static void validateRange(double value, double min, double max, String fieldName) {
        if (Double.isNaN(value) || value < min || value > max) {
            throw new ValidationException(fieldName + " must be between " + min + " and " + max + ".");
        }
    }

    public static void validateRating(Integer rating) {
        if (rating != null && (rating < 1 || rating > 5)) {
            throw new ValidationException("Rating must be between 1 and 5.");
        }
    }

    public static String validateOptionalUrl(String url, String fieldName) {
        if (url == null || url.isBlank()) {
            return "";
        }
        String trimmed = url.trim();
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))
                    || uri.getHost() == null || uri.getHost().isBlank()) {
                throw new ValidationException(fieldName + " must be a valid http(s) URL.");
            }
            return trimmed;
        } catch (IllegalArgumentException e) {
            throw new ValidationException(fieldName + " must be a valid http(s) URL.");
        }
    }

    public static String sanitizeCardNumber(String rawNumber) {
        if (rawNumber == null) {
            throw new ValidationException("Card number cannot be null.");
        }
        return rawNumber.replaceAll("[\\s-]+", "");
    }

    public static CardBrand detectAndValidateCardNumber(String rawNumber) {
        String digits = sanitizeCardNumber(rawNumber);
        if (!DIGITS_ONLY.matcher(digits).matches() || digits.length() != 16) {
            throw new ValidationException("Card number must contain exactly 16 digits.");
        }
        CardBrand brand = CardBrand.fromCardNumber(digits)
                .orElseThrow(() -> new ValidationException("Unsupported card brand. Only Visa (starts with 4) and Mastercard (starts with 51-55 or 2221-2720) are accepted."));
        if (!passesLuhnCheck(digits)) {
            throw new ValidationException("Card number failed checksum validation.");
        }
        return brand;
    }

    public static void validateCvv(String cvv) {
        String trimmed = requireNonBlank(cvv, "CVV");
        if (!DIGITS_ONLY.matcher(trimmed).matches() || trimmed.length() != 3) {
            throw new ValidationException("CVV must be exactly 3 digits.");
        }
    }

    public static void validateCardExpiry(YearMonth expiry, YearMonth currentMonth) {
        if (expiry == null) {
            throw new ValidationException("Card expiration date cannot be null.");
        }
        if (expiry.isBefore(currentMonth)) {
            throw new ValidationException("Card has expired.");
        }
    }

    public static String maskCardNumber(String rawNumber) {
        String digits = sanitizeCardNumber(rawNumber);
        if (digits.length() < 4) {
            return "****";
        }
        return "****-****-****-" + digits.substring(digits.length() - 4);
    }

    public static boolean passesLuhnCheck(String digits) {
        int sum = 0;
        boolean doubleDigit = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int digit = digits.charAt(i) - '0';
            if (doubleDigit) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
            doubleDigit = !doubleDigit;
        }
        return sum % 10 == 0;
    }
}
