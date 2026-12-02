package com.watchit.cli;

/**
 * ANSI color palette and visual micro-components (progress bars, stars, badges)
 * honoring the NO_COLOR convention and degrading gracefully when ANSI is disabled.
 */
public final class ConsoleTheme {
    private static final String RESET = "\u001B[0m";
    private static final String BOLD = "\u001B[1m";
    private static final String DIM = "\u001B[2m";

    private static final String RED = "\u001B[31m";
    private static final String GREEN = "\u001B[32m";
    private static final String YELLOW = "\u001B[33m";
    private static final String BLUE = "\u001B[34m";
    private static final String MAGENTA = "\u001B[35m";
    private static final String CYAN = "\u001B[36m";
    private static final String WHITE = "\u001B[97m";
    private static final String BRIGHT_CYAN = "\u001B[96m";
    private static final String BRIGHT_YELLOW = "\u001B[93m";
    private static final String BRIGHT_GREEN = "\u001B[92m";
    private static final String BRIGHT_RED = "\u001B[91m";

    private final boolean ansiEnabled;

    public ConsoleTheme(boolean ansiEnabled) {
        this.ansiEnabled = ansiEnabled;
    }

    public static ConsoleTheme detectSystem() {
        String noColor = System.getenv("NO_COLOR");
        if (noColor != null && !noColor.isBlank()) {
            return new ConsoleTheme(false);
        }
        String prop = System.getProperty("watchit.color");
        if (prop != null && !prop.isBlank()) {
            return new ConsoleTheme(Boolean.parseBoolean(prop));
        }
        // Enable ANSI on modern terminals (Windows Terminal, PowerShell, macOS/Linux TTY, VS Code)
        boolean hasConsole = System.console() != null
                || System.getenv("WT_SESSION") != null
                || System.getenv("TERM_PROGRAM") != null
                || System.getenv("TERM") != null;
        return new ConsoleTheme(hasConsole);
    }

    public boolean isAnsiEnabled() {
        return ansiEnabled;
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
            return dim("[" + "░".repeat(width) + "] 0/0");
        }
        int clamped = Math.min(Math.max(used, 0), total);
        int filled = (int) Math.round(((double) clamped / total) * width);
        String bar = "█".repeat(filled) + "░".repeat(Math.max(0, width - filled));
        double ratio = (double) clamped / total;
        String coloredBar;
        if (ratio >= 1.0) {
            coloredBar = error(bar);
        } else if (ratio >= 0.8) {
            coloredBar = warning(bar);
        } else {
            coloredBar = success(bar);
        }
        return "[" + coloredBar + "] " + clamped + "/" + total;
    }

    public String starRating(double ratingOutOf5) {
        int fullStars = (int) Math.round(Math.max(0.0, Math.min(5.0, ratingOutOf5)));
        String stars = "★".repeat(fullStars) + "☆".repeat(5 - fullStars);
        return gold(stars) + " " + String.format("%.1f", ratingOutOf5);
    }

    public String horizontalBar(long value, long max, int width) {
        if (max <= 0 || value <= 0) {
            return dim("░".repeat(width));
        }
        int filled = (int) Math.max(1, Math.round(((double) value / max) * width));
        return accent("█".repeat(Math.min(filled, width))) + dim("░".repeat(Math.max(0, width - filled)));
    }

    public static String truncate(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, Math.max(0, maxLength - 1)) + "…";
    }

    private String style(String codes, String text) {
        if (!ansiEnabled || text == null || text.isEmpty()) {
            return text == null ? "" : text;
        }
        return codes + text + RESET;
    }
}
