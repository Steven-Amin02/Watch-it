package com.watchit.cli;

import com.watchit.domain.model.CastMember;
import com.watchit.domain.model.Director;
import com.watchit.domain.model.Language;
import com.watchit.domain.model.Movie;
import com.watchit.domain.model.Plan;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Single centralized console I/O abstraction replacing competing Scanner(System.in) instances.
 */
public final class ConsoleIO {
    private static final DateTimeFormatter EXPIRY_MM_YY = DateTimeFormatter.ofPattern("MM/yy");
    private static final DateTimeFormatter EXPIRY_YYYY_MM = DateTimeFormatter.ofPattern("yyyy-MM");

    private final BufferedReader reader;
    private final PrintStream out;

    public ConsoleIO(InputStream in, PrintStream out) {
        this.reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        this.out = out;
    }

    public static ConsoleIO system() {
        return new ConsoleIO(System.in, System.out);
    }

    public void println(String text) {
        out.println(text);
    }

    public void println() {
        out.println();
    }

    public void printf(String format, Object... args) {
        out.printf(format, args);
    }

    public void printHeader(String title) {
        out.println();
        out.println("============================================================");
        out.println("  " + title);
        out.println("============================================================");
    }

    public void printDivider() {
        out.println("------------------------------------------------------------");
    }

    public void printSuccess(String message) {
        out.println("[OK] " + message);
    }

    public void printWarning(String message) {
        out.println("[!] " + message);
    }

    public void printError(String message) {
        out.println("[ERROR] " + message);
    }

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
                printError("Invalid number. Please enter an integer between " + min + " and " + max + ".");
            }
        }
    }

    public Integer readOptionalInt(String prompt, int min, int max) {
        while (true) {
            String raw = readLine(prompt);
            if (raw.isBlank()) {
                return null;
            }
            try {
                int parsed = Integer.parseInt(raw);
                if (parsed >= min && parsed <= max) {
                    return parsed;
                }
                printError("Please enter a number between " + min + " and " + max + ", or press Enter to skip.");
            } catch (NumberFormatException e) {
                printError("Invalid integer. Press Enter to skip or enter a valid number.");
            }
        }
    }

    public double readDouble(String prompt, double min, double max) {
        while (true) {
            String raw = readLine(prompt);
            try {
                double parsed = Double.parseDouble(raw);
                if (parsed >= min && parsed <= max) {
                    return parsed;
                }
                printError("Please enter a value between " + min + " and " + max + ".");
            } catch (NumberFormatException e) {
                printError("Invalid decimal number. Please try again.");
            }
        }
    }

    public Double readOptionalDouble(String prompt, double min, double max) {
        while (true) {
            String raw = readLine(prompt);
            if (raw.isBlank()) {
                return null;
            }
            try {
                double parsed = Double.parseDouble(raw);
                if (parsed >= min && parsed <= max) {
                    return parsed;
                }
                printError("Please enter a value between " + min + " and " + max + ", or press Enter to skip.");
            } catch (NumberFormatException e) {
                printError("Invalid number. Press Enter to skip or enter a valid decimal.");
            }
        }
    }

    public LocalDate readDate(String prompt) {
        while (true) {
            String raw = readLine(prompt);
            try {
                return LocalDate.parse(raw);
            } catch (DateTimeParseException e) {
                printError("Invalid date format. Please use yyyy-MM-dd (e.g., 2024-03-15).");
            }
        }
    }

    public LocalDate readOptionalDate(String prompt) {
        while (true) {
            String raw = readLine(prompt);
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

    public boolean readYesNo(String prompt) {
        while (true) {
            String raw = readLine(prompt).toLowerCase();
            if (raw.equals("y") || raw.equals("yes")) {
                return true;
            }
            if (raw.equals("n") || raw.equals("no")) {
                return false;
            }
            printError("Please answer 'y' or 'n'.");
        }
    }

    public void printMovieTable(List<Movie> movies) {
        if (movies.isEmpty()) {
            println("  (No movies found.)");
            return;
        }
        printDivider();
        printf("%-10s %-26s %-12s %-6s %-6s %-7s %-12s%n",
                "ID", "Title", "Genre", "IMDb", "Rate", "Views", "Released");
        printDivider();
        for (Movie movie : movies) {
            String title = movie.getTitle().length() > 25
                    ? movie.getTitle().substring(0, 22) + "..."
                    : movie.getTitle();
            printf("%-10s %-26s %-12s %-6.1f %-6.2f %-7d %-12s%n",
                    movie.getId(),
                    title,
                    movie.getGenre(),
                    movie.getImdbScore(),
                    movie.getUserRating(),
                    movie.getViews(),
                    movie.getReleaseDate());
        }
        printDivider();
    }

    public void printMovieDetails(Movie movie) {
        printDivider();
        printf("%-18s: %s%n", "Movie ID", movie.getId());
        printf("%-18s: %s%n", "Title", movie.getTitle());
        printf("%-18s: %s%n", "Release Date", movie.getReleaseDate());
        printf("%-18s: %.0f min%n", "Duration", movie.getDurationMinutes());
        printf("%-18s: %s%n", "Genre", movie.getGenre());
        printf("%-18s: %.1f / 10%n", "IMDb Score", movie.getImdbScore());
        printf("%-18s: %.2f / 5 (%d ratings)%n", "User Rating", movie.getUserRating(), movie.getRatingCount());
        printf("%-18s: %d%n", "Views", movie.getViews());
        printf("%-18s: $%,.2f%n", "Budget", movie.getBudget());
        printf("%-18s: $%,.2f%n", "Revenue", movie.getRevenue());
        printf("%-18s: $%,.2f%n", "Profitability", movie.getProfitability());
        printf("%-18s: %s%n", "Country", movie.getCountry());
        printf("%-18s: %s%n", "Poster URL", movie.getPosterUrl().isBlank() ? "N/A" : movie.getPosterUrl());

        Director director = movie.getDirector();
        if (director != null) {
            printf("%-18s: %s (%s)%n", "Director", director.getFullName(), director.getNationality());
        } else {
            printf("%-18s: Unknown%n", "Director");
        }

        String langs = movie.getLanguages().isEmpty()
                ? "N/A"
                : movie.getLanguages().stream().map(Language::formatted).collect(Collectors.joining(", "));
        printf("%-18s: %s%n", "Languages", langs);

        String castNames = movie.getCast().isEmpty()
                ? "N/A"
                : movie.getCast().stream().map(CastMember::getFullName).collect(Collectors.joining(", "));
        printf("%-18s: %s%n", "Cast", castNames);
        printDivider();
    }

    public void printPlansTable(List<Plan> plans) {
        println("------------------------------------------------------------------------------------------------");
        printf("%-10s %-10s %-10s %-10s %-10s %-10s %-30s%n",
                "Plan", "Movies/Mo", "Price", "Quality", "Devices", "Family", "Benefits");
        println("------------------------------------------------------------------------------------------------");
        for (Plan plan : plans) {
            printf("%-10s %-10d $%-9.2f %-10s %-10d %-10d %-30s%n",
                    plan.getTier().getDisplayName(),
                    plan.getMaxMoviesPerMonth(),
                    plan.getMonthlyPrice(),
                    plan.getResolution(),
                    plan.getDeviceAccess(),
                    plan.getFamilySharing(),
                    plan.getAdditionalBenefit());
        }
        println("------------------------------------------------------------------------------------------------");
    }

    public static final class EndOfInputException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}
