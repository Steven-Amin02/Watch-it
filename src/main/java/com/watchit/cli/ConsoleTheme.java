package com.watchit.cli;

/**
 * ANSI color palette and visual micro-components (progress bars, stars, badges)
 * honoring the NO_COLOR convention and delegating all glyphs to ConsoleSymbols.
 */
public final class ConsoleTheme {
    private static final String RESET = "\u001B[0m";
    private static final String BOLD = "\u001B[1m";
    private static final String DIM = "\u001B[2m";

    private static final String YELLOW = "\u001B[33m";
    private static final String MAGENTA = "\u001B[35m";
    private static final String CYAN = "\u001B[36m";
    private static final String WHITE = "\u001B[97m";
    private static final String BRIGHT_CYAN = "\u001B[96m";
    private static final String BRIGHT_YELLOW = "\u001B[93m";
    private static final String BRIGHT_GREEN = "\u001B[92m";
    private static final String BRIGHT_RED = "\u001B[91m";

    private final boolean ansiEnabled;
    private final ConsoleSymbols symbols;

    public ConsoleTheme(boolean ansiEnabled) {
        this(ansiEnabled, ConsoleSymbols.ASCII);
    }

    public ConsoleTheme(boolean ansiEnabled, ConsoleSymbols symbols) {
        this.ansiEnabled = ansiEnabled;
        this.symbols = symbols;
    }

    public static ConsoleTheme detectSystem() {
        ConsoleSymbols detectedSymbols = ConsoleSymbols.detectSystem();
        String noColor = System.getenv("NO_COLOR");
        if (noColor != null && !noColor.isBlank()) {
            return new ConsoleTheme(false, detectedSymbols);
        }
        String prop = System.getProperty("watchit.color");
        if (prop != null && !prop.isBlank()) {
            return new ConsoleTheme(Boolean.parseBoolean(prop), detectedSymbols);
        }
        boolean hasTerminal = System.console() != null
                || System.getenv("WT_SESSION") != null
                || System.getenv("TERM_PROGRAM") != null
                || System.getenv("TERM") != null;
        return new ConsoleTheme(hasTerminal, detectedSymbols);
    }

    public boolean isAnsiEnabled() {
        return ansiEnabled;
    }

    public ConsoleSymbols symbols() {
        return symbols;
    }

    public String bold(String text) {
        return style(BOLD, text);
    }

    public String dim(String text) {
        return style(DIM, text);
    }

    public String brand(String text) {
        return style(BOLD + BRIGHT_CYAN, text);
    }

    public String accent(String text) {
        return style(CYAN, text);
    }

    public String highlight(String text) {
        return style(BOLD + WHITE, text);
    }

    public String success(String text) {
        return style(BRIGHT_GREEN, text);
    }

    public String warning(String text) {
        return style(BRIGHT_YELLOW, text);
    }

    public String error(String text) {
        return style(BRIGHT_RED, text);
    }

    public String gold(String text) {
        return style(YELLOW, text);
    }

    public String badge(String text) {
        return style(BOLD + MAGENTA, "[" + text + "]");
    }

    public String keyHint(String key) {
        return style(BOLD + BRIGHT_CYAN, "[" + key + "]");
    }

    public String progressBar(int used, int total, int width) {
        if (total <= 0) {
            return dim("[" + symbols.barEmpty().repeat(width) + "] 0/0");
        }
        int clamped = Math.min(Math.max(used, 0), total);
        int filled = (int) Math.round(((double) clamped / total) * width);
        String filledPart = symbols.barFull().repeat(filled);
        String emptyPart = symbols.barEmpty().repeat(Math.max(0, width - filled));
        double ratio = (double) clamped / total;
        String coloredFilled;
        if (ratio >= 1.0) {
            coloredFilled = error(filledPart);
        } else if (ratio >= 0.8) {
            coloredFilled = warning(filledPart);
        } else {
            coloredFilled = success(filledPart);
        }
        return "[" + coloredFilled + dim(emptyPart) + "] " + clamped + "/" + total;
    }

    public String starRating(double ratingOutOf5) {
        int fullStars = (int) Math.round(Math.max(0.0, Math.min(5.0, ratingOutOf5)));
        String filled = gold(symbols.starFull().repeat(fullStars));
        String empty = dim(symbols.starEmpty().repeat(5 - fullStars));
        return filled + empty + " " + String.format("%.1f", ratingOutOf5);
    }

    public String horizontalBar(long value, long max, int width) {
        if (max <= 0 || value <= 0) {
            return dim(symbols.barEmpty().repeat(width));
        }
        int filled = (int) Math.max(1, Math.round(((double) value / max) * width));
        return accent(symbols.barFull().repeat(Math.min(filled, width)))
                + dim(symbols.barEmpty().repeat(Math.max(0, width - filled)));
    }

    public String truncate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        if (text.length() <= maxLength) {
            return text;
        }
        String ell = symbols.ellipsis();
        int keep = Math.max(0, maxLength - ell.length());
        return text.substring(0, keep) + ell;
    }

    public static String formatCompactMoney(double amount) {
        double abs = Math.abs(amount);
        String sign = amount < 0 ? "-" : "";
        if (abs >= 1_000_000_000.0) {
            return String.format("%s$%.2fB", sign, abs / 1_000_000_000.0);
        }
        if (abs >= 1_000_000.0) {
            return String.format("%s$%.1fM", sign, abs / 1_000_000.0);
        }
        if (abs >= 1_000.0) {
            return String.format("%s$%.1fK", sign, abs / 1_000.0);
        }
        return String.format("%s$%.0f", sign, abs);
    }

    private String style(String codes, String text) {
        if (!ansiEnabled || text == null || text.isEmpty()) {
            return text == null ? "" : text;
        }
        return codes + text + RESET;
    }
}
