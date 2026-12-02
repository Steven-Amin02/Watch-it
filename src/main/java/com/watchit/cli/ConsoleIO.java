package com.watchit.cli;

import com.watchit.domain.model.CastMember;
import com.watchit.domain.model.Director;
import com.watchit.domain.model.Language;
import com.watchit.domain.model.Movie;
import com.watchit.domain.model.Plan;
import com.watchit.domain.model.PlanTier;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Single centralized console I/O engine with encoding-safe box drawing, breadcrumbs,
 * cancelable form inputs, password masking, and clean tabular formatting.
 */
public final class ConsoleIO {
    public static final String CANCEL_TOKEN = "cancel";

    private static final int PANEL_WIDTH = 78;
    private static final Pattern ANSI_ESCAPE = Pattern.compile("\\u001B\\[[;\\d]*m");
    private static final DateTimeFormatter EXPIRY_MM_YY = DateTimeFormatter.ofPattern("MM/yy");
    private static final DateTimeFormatter EXPIRY_YYYY_MM = DateTimeFormatter.ofPattern("yyyy-MM");

    private final BufferedReader reader;
    private final PrintStream out;
    private final Console systemConsole;
    private final ConsoleTheme theme;
    private final boolean interactive;

    public ConsoleIO(InputStream in, PrintStream out) {
        this(in, out, null, new ConsoleTheme(false, ConsoleSymbols.ASCII), false, StandardCharsets.UTF_8);
    }

    public ConsoleIO(InputStream in, PrintStream out, Console systemConsole, ConsoleTheme theme, boolean interactive, Charset inputCharset) {
        this.reader = new BufferedReader(new InputStreamReader(in, inputCharset));
        this.out = out;
        this.systemConsole = systemConsole;
        this.theme = theme;
        this.interactive = interactive;
    }

    public static ConsoleIO system() {
        Console console = System.console();
        ConsoleTheme detected = ConsoleTheme.detectSystem();
        Charset inCharset = console != null ? console.charset() : Charset.defaultCharset();
        // Use System.out directly so JVM respects the OS terminal's active stdout.encoding without mojibake.
        return new ConsoleIO(System.in, System.out, console, detected, console != null, inCharset);
    }

    public ConsoleTheme theme() {
        return theme;
    }

    public ConsoleSymbols symbols() {
        return theme.symbols();
    }

    public boolean isInteractive() {
        return interactive;
    }

    // ------------------------------------------------------------------
    // Output primitives & layout widgets
    // ------------------------------------------------------------------

    public void println(String text) {
        out.println(text);
    }

    public void println() {
        out.println();
    }

    public void printf(String format, Object... args) {
        out.printf(format, args);
    }

    public void printBanner() {
        ConsoleSymbols s = symbols();
        out.println();
        out.println(theme.brand(s.topLeft() + s.horizontal().repeat(PANEL_WIDTH - 2) + s.topRight()));
        printBoxRow(theme.brand(s.play() + "  W A T C H I T")
                + theme.dim("  " + s.dash() + "  Terminal Streaming Platform"), true);
        out.println(theme.brand(s.bottomLeft() + s.horizontal().repeat(PANEL_WIDTH - 2) + s.bottomRight()));
    }

    public void printScreenHeader(String breadcrumb, String statusLine) {
        ConsoleSymbols s = symbols();
        out.println();
        out.println(theme.accent(s.topLeft() + s.horizontal().repeat(PANEL_WIDTH - 2) + s.topRight()));
        printBoxRow(theme.brand("WATCHIT") + theme.dim("  " + s.crumb() + "  ") + theme.highlight(breadcrumb), false);
        if (statusLine != null && !statusLine.isBlank()) {
            printBoxRow(statusLine, false);
        }
        out.println(theme.accent(s.bottomLeft() + s.horizontal().repeat(PANEL_WIDTH - 2) + s.bottomRight()));
    }

    private void printBoxRow(String content, boolean brandBorder) {
        ConsoleSymbols s = symbols();
        String border = brandBorder ? theme.brand(s.vertical()) : theme.accent(s.vertical());
        int innerWidth = PANEL_WIDTH - 4;
        int visibleLen = visibleLength(content);
        if (visibleLen <= innerWidth) {
            out.println(border + "  " + content + " ".repeat(innerWidth - visibleLen) + border);
        } else {
            out.println(border + "  " + content);
        }
    }

    private int visibleLength(String text) {
        if (text == null) {
            return 0;
        }
        return ANSI_ESCAPE.matcher(text).replaceAll("").length();
    }

    public void printSectionTitle(String title) {
        ConsoleSymbols s = symbols();
        out.println();
        out.println(theme.highlight(s.section() + " " + title));
        out.println(theme.dim(s.horizontal().repeat(PANEL_WIDTH)));
    }

    public void printDivider() {
        out.println(theme.dim(symbols().horizontal().repeat(PANEL_WIDTH)));
    }

    public void printMenuOption(String key, String label, String hint) {
        String keyPart = theme.keyHint(key);
        if (hint != null && !hint.isBlank()) {
            out.println("  " + keyPart + " " + label + " " + theme.dim(symbols().dash() + " " + hint));
        } else {
            out.println("  " + keyPart + " " + label);
        }
    }

    public void printSuccess(String message) {
        out.println(theme.success("  " + symbols().ok() + " " + message));
    }

    public void printWarning(String message) {
        out.println(theme.warning("  " + symbols().warn() + " " + message));
    }

    public void printError(String message) {
        out.println(theme.error("  " + symbols().err() + " " + message));
    }

    public void printInfo(String message) {
        out.println(theme.dim("  " + symbols().info() + " " + message));
    }

    public void pause() {
        if (!interactive) {
            return;
        }
        out.println();
        readLine(theme.dim("  Press Enter to continue..."));
    }

    // ------------------------------------------------------------------
    // Domain visual tables & cards
    // ------------------------------------------------------------------

    public void printNumberedMovieTable(List<Movie> movies, Set<String> watchlistIds) {
        if (movies.isEmpty()) {
            printInfo("No movies match this view.");
            return;
        }
        ConsoleSymbols s = symbols();
        printDivider();
        printf("  %-5s %-28s %-10s %-6s %-8s %-7s %-6s%n",
                "#", "Title", "Genre", "IMDb", "Rating", "Views", "Year");
        printDivider();
        for (int i = 0; i < movies.size(); i++) {
            Movie m = movies.get(i);
            boolean saved = watchlistIds != null && watchlistIds.contains(m.getId());
            String titlePrefix = saved ? s.savedStar() + " " : "";
            String title = theme.truncate(titlePrefix + m.getTitle(), 27);
            String year = m.getReleaseDate() != null ? String.valueOf(m.getReleaseDate().getYear()) : "----";
            String ratingDisplay = m.getRatingCount() > 0 ? String.format("%.1f/5", m.getUserRating()) : "  -- ";
            printf("  %-5s %-28s %-10s %-6.1f %-8s %-7d %-6s%n",
                    "[" + (i + 1) + "]",
                    title,
                    theme.truncate(m.getGenre(), 9),
                    m.getImdbScore(),
                    ratingDisplay,
                    m.getViews(),
                    year);
        }
        printDivider();
        if (watchlistIds != null && !watchlistIds.isEmpty()) {
            out.println(theme.dim("  " + s.savedStar() + " = In your Watchlist"));
        }
    }

    public void printMovieDetailCard(Movie movie, boolean inWatchlist) {
        ConsoleSymbols s = symbols();
        String sep = " " + s.dot() + " ";
        out.println();
        out.println(theme.accent(s.topLeft() + s.horizontal().repeat(PANEL_WIDTH - 2) + s.topRight()));
        String year = movie.getReleaseDate() != null ? String.valueOf(movie.getReleaseDate().getYear()) : "N/A";
        String badge = inWatchlist ? "  " + theme.badge("IN WATCHLIST") : "";
        printBoxRow(theme.highlight(movie.getTitle())
                + theme.dim(" (" + year + ")" + sep + movie.getId()) + badge, false);
        printBoxRow(theme.accent(movie.getGenre())
                + theme.dim(sep) + String.format("%.0f min", movie.getDurationMinutes())
                + theme.dim(sep) + movie.getCountry()
                + theme.dim(sep + "IMDb ") + theme.gold(s.starFull() + " " + String.format("%.1f/10", movie.getImdbScore())), false);
        out.println(theme.accent(s.midLeft() + s.horizontal().repeat(PANEL_WIDTH - 2) + s.midRight()));

        String userRating = movie.getRatingCount() > 0
                ? theme.starRating(movie.getUserRating()) + theme.dim(" (" + movie.getRatingCount() + " ratings)")
                : theme.dim("No user ratings yet");
        printBoxRow(String.format("%-13s %s", "User Rating:", userRating), false);
        printBoxRow(String.format("%-13s %,d views", "Popularity:", movie.getViews()), false);
        printBoxRow(String.format("%-13s %s", "Released:", movie.getReleaseDate()), false);

        Director director = movie.getDirector();
        String dirText = director != null
                ? director.getFullName() + " (" + director.getNationality() + ")"
                : "Unknown";
        printBoxRow(String.format("%-13s %s", "Director:", theme.truncate(dirText, 58)), false);

        String castText = movie.getCast().isEmpty()
                ? "N/A"
                : movie.getCast().stream().map(CastMember::getFullName).collect(Collectors.joining(", "));
        printBoxRow(String.format("%-13s %s", "Cast:", theme.truncate(castText, 58)), false);

        String langsText = movie.getLanguages().isEmpty()
                ? "N/A"
                : movie.getLanguages().stream().map(Language::formatted).collect(Collectors.joining(", "));
        printBoxRow(String.format("%-13s %s", "Languages:", theme.truncate(langsText, 58)), false);

        String financials = "Budget " + ConsoleTheme.formatCompactMoney(movie.getBudget())
                + sep + "Box Office " + ConsoleTheme.formatCompactMoney(movie.getRevenue())
                + sep + "Net " + ConsoleTheme.formatCompactMoney(movie.getProfitability());
        printBoxRow(String.format("%-13s %s", "Financials:", financials), false);
        out.println(theme.accent(s.bottomLeft() + s.horizontal().repeat(PANEL_WIDTH - 2) + s.bottomRight()));
    }

    public void printPlansTable(List<Plan> plans, PlanTier currentTier) {
        ConsoleSymbols s = symbols();
        out.println(theme.dim(s.horizontal().repeat(PANEL_WIDTH)));
        printf("  %-13s %-6s %-9s %-8s %-7s %-6s %-23s%n",
                "Plan", "Limit", "Price", "Quality", "Device", "Fam", "Benefits");
        out.println(theme.dim(s.horizontal().repeat(PANEL_WIDTH)));
        for (Plan plan : plans) {
            String name = plan.getTier().getDisplayName();
            if (currentTier != null && plan.getTier() == currentTier) {
                name = name + " *";
            }
            printf("  %-13s %-6d $%-8.2f %-8s %-7d %-6d %-23s%n",
                    name,
                    plan.getMaxMoviesPerMonth(),
                    plan.getMonthlyPrice(),
                    theme.truncate(plan.getResolution(), 7),
                    plan.getDeviceAccess(),
                    plan.getFamilySharing(),
                    theme.truncate(plan.getAdditionalBenefit(), 22));
        }
        out.println(theme.dim(s.horizontal().repeat(PANEL_WIDTH)));
        if (currentTier != null) {
            out.println(theme.dim("  * = Your current plan"));
        }
    }

    // ------------------------------------------------------------------
    // Input prompts (with validation, defaults, masking, and cancel support)
    // ------------------------------------------------------------------

    public String readLine(String prompt) {
        out.print(prompt);
        out.flush();
        try {
            String line = reader.readLine();
            if (line == null) {
                throw new EndOfInputException();
            }
            return line.trim();
        } catch (IOException e) {
            throw new EndOfInputException();
        }
    }

    public String readPassword(String prompt) {
        if (systemConsole != null) {
            out.print(prompt);
            out.flush();
            char[] chars = systemConsole.readPassword();
            if (chars == null) {
                throw new EndOfInputException();
            }
            String value = new String(chars).trim();
            java.util.Arrays.fill(chars, ' ');
            return value;
        }
        return readLine(prompt);
    }

    public String readCancelableNonBlank(String prompt) {
        while (true) {
            String value = readLine(prompt);
            if (value.equalsIgnoreCase(CANCEL_TOKEN)) {
                throw new FormCancelledException();
            }
            if (!value.isBlank()) {
                return value;
            }
            printError("Value cannot be empty. (Type '" + CANCEL_TOKEN + "' to abort.)");
        }
    }

    public String readCancelablePassword(String prompt) {
        while (true) {
            String value = readPassword(prompt);
            if (value.equalsIgnoreCase(CANCEL_TOKEN)) {
                throw new FormCancelledException();
            }
            if (!value.isBlank()) {
                return value;
            }
            printError("Password cannot be empty. (Type '" + CANCEL_TOKEN + "' to abort.)");
        }
    }

    public String readNonBlank(String prompt) {
        while (true) {
            String value = readLine(prompt);
            if (!value.isBlank()) {
                return value;
            }
            printError("Value cannot be empty. Please try again.");
        }
    }

    public String readOptional(String prompt) {
        String value = readLine(prompt);
        if (value.equalsIgnoreCase(CANCEL_TOKEN)) {
            throw new FormCancelledException();
        }
        return value.isBlank() ? null : value;
    }

    public int readIntInRange(String prompt, int min, int max) {
        while (true) {
            String raw = readLine(prompt);
            try {
                int parsed = Integer.parseInt(raw);
                if (parsed >= min && parsed <= max) {
                    return parsed;
                }
                printError("Please enter a number between " + min + " and " + max + ".");
            } catch (NumberFormatException e) {
                printError("Invalid choice. Enter a number between " + min + " and " + max + ".");
            }
        }
    }

    public Integer readOptionalInt(String prompt, int min, int max) {
        while (true) {
            String raw = readLine(prompt);
            if (raw.equalsIgnoreCase(CANCEL_TOKEN)) {
                throw new FormCancelledException();
            }
            if (raw.isBlank()) {
                return null;
            }
            try {
                int parsed = Integer.parseInt(raw);
                if (parsed >= min && parsed <= max) {
                    return parsed;
                }
                printError("Enter a number between " + min + " and " + max + ", or press Enter to skip.");
            } catch (NumberFormatException e) {
                printError("Invalid integer. Press Enter to skip or enter a valid number.");
            }
        }
    }

    public double readDouble(String prompt, double min, double max) {
        while (true) {
            String raw = readLine(prompt);
            if (raw.equalsIgnoreCase(CANCEL_TOKEN)) {
                throw new FormCancelledException();
            }
            try {
                double parsed = Double.parseDouble(raw);
                if (parsed >= min && parsed <= max) {
                    return parsed;
                }
                printError("Please enter a value between " + min + " and " + max + ".");
            } catch (NumberFormatException e) {
                printError("Invalid number. Please try again (or type 'cancel').");
            }
        }
    }

    public Double readOptionalDouble(String prompt, double min, double max) {
        while (true) {
            String raw = readLine(prompt);
            if (raw.equalsIgnoreCase(CANCEL_TOKEN)) {
                throw new FormCancelledException();
            }
            if (raw.isBlank()) {
                return null;
            }
            try {
                double parsed = Double.parseDouble(raw);
                if (parsed >= min && parsed <= max) {
                    return parsed;
                }
                printError("Enter a value between " + min + " and " + max + ", or press Enter to skip.");
            } catch (NumberFormatException e) {
                printError("Invalid number. Press Enter to skip or enter a valid decimal.");
            }
        }
    }

    public LocalDate readDate(String prompt) {
        while (true) {
            String raw = readLine(prompt);
            if (raw.equalsIgnoreCase(CANCEL_TOKEN)) {
                throw new FormCancelledException();
            }
            try {
                return LocalDate.parse(raw);
            } catch (DateTimeParseException e) {
                printError("Invalid date format. Use yyyy-MM-dd (e.g., 2024-03-15) or type 'cancel'.");
            }
        }
    }

    public LocalDate readOptionalDate(String prompt) {
        while (true) {
            String raw = readLine(prompt);
            if (raw.equalsIgnoreCase(CANCEL_TOKEN)) {
                throw new FormCancelledException();
            }
            if (raw.isBlank()) {
                return null;
            }
            try {
                return LocalDate.parse(raw);
            } catch (DateTimeParseException e) {
                printError("Invalid date format. Use yyyy-MM-dd or press Enter to skip.");
            }
        }
    }

    public YearMonth readCardExpiry(String prompt) {
        while (true) {
            String raw = readLine(prompt);
            if (raw.equalsIgnoreCase(CANCEL_TOKEN)) {
                throw new FormCancelledException();
            }
            try {
                if (raw.matches("^\\d{2}/\\d{2}$")) {
                    return YearMonth.parse(raw, EXPIRY_MM_YY);
                }
                return YearMonth.parse(raw, EXPIRY_YYYY_MM);
            } catch (DateTimeParseException e) {
                printError("Invalid expiry format. Use MM/yy (e.g., 12/28) or yyyy-MM (e.g., 2028-12).");
            }
        }
    }

    public boolean readYesNo(String prompt, boolean defaultYes) {
        String suffix = defaultYes ? " [Y/n]: " : " [y/N]: ";
        while (true) {
            String raw = readLine(prompt + suffix).toLowerCase();
            if (raw.isBlank()) {
                return defaultYes;
            }
            if (raw.equals("y") || raw.equals("yes")) {
                return true;
            }
            if (raw.equals("n") || raw.equals("no")) {
                return false;
            }
            printError("Please enter 'y' or 'n' (or press Enter for default).");
        }
    }

    public static final class EndOfInputException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    public static final class FormCancelledException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}
