package com.watchit.cli;

import com.watchit.domain.model.Movie;
import com.watchit.domain.model.Series;
import com.watchit.domain.model.User;
import com.watchit.domain.model.WatchRecord;
import com.watchit.exception.WatchItException;
import com.watchit.service.AuthService;
import com.watchit.service.DiscoveryService;
import com.watchit.service.MovieService;
import com.watchit.service.SeriesService;
import com.watchit.service.WatchService;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Streamlined User Home hub connecting Discover, Smart Search, Personal Library,
 * Subscription & Billing, and Account Settings into cohesive, dead-end-free flows.
 */
public final class UserMenuController {
    private static final int RECENT_DAYS_WINDOW = 10;
    private static final int DEFAULT_RECOMMENDATION_LIMIT = 6;

    private final ConsoleIO io;
    private final AuthService authService;
    private final MovieService movieService;
    private final SeriesService seriesService;
    private final DiscoveryService discoveryService;
    private final WatchService watchService;
    private final MovieExplorerController movieExplorer;
    private final SubscriptionMenuController subscriptionMenuController;

    public UserMenuController(
            ConsoleIO io,
            AuthService authService,
            MovieService movieService,
            SeriesService seriesService,
            DiscoveryService discoveryService,
            WatchService watchService,
            MovieExplorerController movieExplorer,
            SubscriptionMenuController subscriptionMenuController
    ) {
        this.io = Objects.requireNonNull(io);
        this.authService = Objects.requireNonNull(authService);
        this.movieService = Objects.requireNonNull(movieService);
        this.seriesService = Objects.requireNonNull(seriesService);
        this.discoveryService = Objects.requireNonNull(discoveryService);
        this.watchService = Objects.requireNonNull(watchService);
        this.movieExplorer = Objects.requireNonNull(movieExplorer);
        this.subscriptionMenuController = Objects.requireNonNull(subscriptionMenuController);
    }

    public void showMenu(User loggedInUser) {
        String userId = loggedInUser.getId();

        while (true) {
            User currentUser = authService.getUserById(userId);
            int watchlistCount = currentUser.getToWatchMovieIds().size();
            int historyCount = watchService.getWatchHistory(userId).size();

            io.printScreenHeader("Home", subscriptionMenuController.formatCompactStatusBar(currentUser));
            subscriptionMenuController.printNotifications(userId);

            io.println();
            io.printMenuOption("1", "Discover & Browse", "For You, All Movies, New Releases, Sort & Series");
            io.printMenuOption("2", "Search Catalog", "Find by title, genre, director, actor, or language");
            io.printMenuOption("3", "My Library", "Watchlist (" + watchlistCount + ") & Watch History (" + historyCount + ")");
            io.printMenuOption("4", "Subscription & Billing", "Plans, checkout, quota & payment receipts");
            io.printMenuOption("5", "Account Settings", "Profile, username, email & password");
            io.printMenuOption("0", "Log Out", null);

            io.println();
            int choice = io.readIntInRange("  Choose option: ", 0, 5);
            try {
                switch (choice) {
                    case 1 -> discoverHub(userId);
                    case 2 -> searchFlow(userId);
                    case 3 -> libraryHub(userId);
                    case 4 -> subscriptionMenuController.showMenu(currentUser);
                    case 5 -> settingsMenu(userId);
                    case 0 -> {
                        io.printSuccess("Signed out of " + currentUser.getUsername() + ".");
                        return;
                    }
                }
            } catch (ConsoleIO.FormCancelledException e) {
                io.printInfo("Cancelled.");
            } catch (WatchItException ex) {
                io.printError(ex.getMessage());
            }
        }
    }

    private void discoverHub(String userId) {
        ConsoleSymbols s = io.symbols();
        String c = " " + s.crumb() + " ";
        while (true) {
            User user = authService.getUserById(userId);
            io.printScreenHeader("Home" + c + "Discover", subscriptionMenuController.formatCompactStatusBar(user));

            io.println();
            io.printMenuOption("1", s.starFull() + " Recommended For You", "Tailored to your genres, directors & cast");
            io.printMenuOption("2", "Browse All Movies", movieService.listAllMovies().size() + " titles in catalog");
            io.printMenuOption("3", "New Releases", "Dropped in the last " + RECENT_DAYS_WINDOW + " days");
            io.printMenuOption("4", "Sort Catalog", "Order by rating, IMDb, views, date, or title");
            io.printMenuOption("5", "Series & Collections", seriesService.listAllSeries().size() + " curated series");
            io.printMenuOption("0", s.back() + " Back to Home", null);

            io.println();
            int choice = io.readIntInRange("  Choose option: ", 0, 5);
            try {
                switch (choice) {
                    case 1 -> openRecommendations(userId);
                    case 2 -> movieExplorer.browseList(
                            userId, "Home" + c + "Discover" + c + "All Movies",
                            "Pick any movie to inspect details, stream, or save to your watchlist.",
                            movieService::listAllMovies);
                    case 3 -> movieExplorer.browseList(
                            userId, "Home" + c + "Discover" + c + "New Releases",
                            "Movies released in the last " + RECENT_DAYS_WINDOW + " days.",
                            () -> movieService.getRecentlyReleasedMovies(RECENT_DAYS_WINDOW));
                    case 4 -> sortFlow(userId);
                    case 5 -> browseSeriesFlow(userId);
                    case 0 -> {
                        return;
                    }
                }
            } catch (ConsoleIO.FormCancelledException e) {
                io.printInfo("Cancelled.");
            } catch (WatchItException ex) {
                io.printError(ex.getMessage());
            }
        }
    }

    private void openRecommendations(String userId) {
        ConsoleSymbols s = io.symbols();
        String c = " " + s.crumb() + " ";
        DiscoveryService.RecommendationResult preview =
                discoveryService.recommendForUser(userId, DEFAULT_RECOMMENDATION_LIMIT);
        String subtitle = preview.fallbackPopular()
                ? "Top-rated picks to get you started (watch & rate movies to personalize)."
                : "Personalized based on your watch history (already-watched titles excluded).";

        movieExplorer.browseList(
                userId,
                "Home" + c + "Discover" + c + "For You",
                subtitle,
                () -> discoveryService.recommendForUser(userId, DEFAULT_RECOMMENDATION_LIMIT).movies()
        );
    }

    private void searchFlow(String userId) {
        ConsoleSymbols s = io.symbols();
        String c = " " + s.crumb() + " ";
        while (true) {
            User user = authService.getUserById(userId);
            io.printScreenHeader("Home" + c + "Search", subscriptionMenuController.formatCompactStatusBar(user));

            io.println();
            io.printMenuOption("1", "Smart Search (All Fields)", "Matches title, genre, director, actor, or language");
            io.printMenuOption("2", "Search by Title", null);
            io.printMenuOption("3", "Search by Genre", null);
            io.printMenuOption("4", "Search by Director", null);
            io.printMenuOption("5", "Search by Actor / Cast", null);
            io.printMenuOption("6", "Search by Language", null);
            io.printMenuOption("0", s.back() + " Back to Home", null);

            io.println();
            int filter = io.readIntInRange("  Choose search mode: ", 0, 6);
            if (filter == 0) {
                return;
            }
            String query = io.readCancelableNonBlank("  Search query (or 'cancel'): ");
            String label = switch (filter) {
                case 1 -> "Smart Search: \"" + query + "\"";
                case 2 -> "Title: \"" + query + "\"";
                case 3 -> "Genre: \"" + query + "\"";
                case 4 -> "Director: \"" + query + "\"";
                case 5 -> "Actor: \"" + query + "\"";
                default -> "Language: \"" + query + "\"";
            };

            movieExplorer.browseList(
                    userId,
                    "Home" + c + "Search" + c + label,
                    "Showing matches for \"" + query + "\".",
                    () -> runSearch(filter, query)
            );
        }
    }

    private List<Movie> runSearch(int filter, String query) {
        return switch (filter) {
            case 1 -> smartSearch(query);
            case 2 -> discoveryService.searchByTitle(query);
            case 3 -> discoveryService.searchByGenre(query);
            case 4 -> discoveryService.searchByDirector(query);
            case 5 -> discoveryService.searchByActor(query);
            default -> discoveryService.searchByLanguage(query);
        };
    }

    private List<Movie> smartSearch(String query) {
        Map<String, Movie> merged = new LinkedHashMap<>();
        for (Movie m : discoveryService.searchByTitle(query)) merged.putIfAbsent(m.getId(), m);
        for (Movie m : discoveryService.searchByGenre(query)) merged.putIfAbsent(m.getId(), m);
        for (Movie m : discoveryService.searchByDirector(query)) merged.putIfAbsent(m.getId(), m);
        for (Movie m : discoveryService.searchByActor(query)) merged.putIfAbsent(m.getId(), m);
        for (Movie m : discoveryService.searchByLanguage(query)) merged.putIfAbsent(m.getId(), m);
        return new ArrayList<>(merged.values());
    }

    private void sortFlow(String userId) {
        ConsoleSymbols s = io.symbols();
        String c = " " + s.crumb() + " ";
        User user = authService.getUserById(userId);
        io.printScreenHeader("Home" + c + "Discover" + c + "Sort", subscriptionMenuController.formatCompactStatusBar(user));

        io.println();
        io.printMenuOption("1", "User Rating", null);
        io.printMenuOption("2", "IMDb Score", null);
        io.printMenuOption("3", "Most / Least Viewed", null);
        io.printMenuOption("4", "Release Date", null);
        io.printMenuOption("5", "Title (A-Z / Z-A)", null);
        io.printMenuOption("0", s.back() + " Back", null);

        int fieldChoice = io.readIntInRange("\n  Sort by: ", 0, 5);
        if (fieldChoice == 0) {
            return;
        }
        io.println();
        io.printMenuOption("1", "High to Low (DESC)", null);
        io.printMenuOption("2", "Low to High (ASC)", null);
        int dirChoice = io.readIntInRange("\n  Direction: ", 1, 2);

        DiscoveryService.MovieSortBy sortBy = switch (fieldChoice) {
            case 1 -> DiscoveryService.MovieSortBy.USER_RATING;
            case 2 -> DiscoveryService.MovieSortBy.IMDB_SCORE;
            case 3 -> DiscoveryService.MovieSortBy.VIEWS;
            case 4 -> DiscoveryService.MovieSortBy.RELEASE_DATE;
            default -> DiscoveryService.MovieSortBy.TITLE;
        };
        DiscoveryService.SortDirection direction = dirChoice == 1
                ? DiscoveryService.SortDirection.DESC
                : DiscoveryService.SortDirection.ASC;

        movieExplorer.browseList(
                userId,
                "Home" + c + "Discover" + c + "Sorted (" + sortBy + " " + direction + ")",
                null,
                () -> discoveryService.sortMovies(sortBy, direction)
        );
    }

    private void browseSeriesFlow(String userId) {
        ConsoleSymbols s = io.symbols();
        String c = " " + s.crumb() + " ";
        while (true) {
            User user = authService.getUserById(userId);
            List<Series> seriesList = seriesService.listAllSeries();
            io.printScreenHeader("Home" + c + "Discover" + c + "Series", subscriptionMenuController.formatCompactStatusBar(user));

            if (seriesList.isEmpty()) {
                io.printInfo("No movie series available yet.");
                io.pause();
                return;
            }
            io.printDivider();
            io.printf("  %-5s %-30s %-12s %-8s%n", "#", "Series", "Released", "Movies");
            io.printDivider();
            for (int i = 0; i < seriesList.size(); i++) {
                Series ser = seriesList.get(i);
                io.printf("  %-5s %-30s %-12s %-8d%n",
                        "[" + (i + 1) + "]",
                        io.theme().truncate(ser.getName(), 29),
                        ser.getReleaseDate(),
                        ser.getMovieCount());
            }
            io.printDivider();

            int pick = io.readIntInRange(
                    "\n  Select series [1-" + seriesList.size() + "] to view movies, or [0] Back: ",
                    0, seriesList.size());
            if (pick == 0) {
                return;
            }
            Series chosen = seriesList.get(pick - 1);
            movieExplorer.browseList(
                    userId,
                    "Home" + c + "Discover" + c + "Series" + c + chosen.getName(),
                    chosen.getDescription(),
                    () -> seriesService.getSeriesDetails(chosen.getId()).movies()
            );
        }
    }

    private void libraryHub(String userId) {
        ConsoleSymbols s = io.symbols();
        String c = " " + s.crumb() + " ";
        while (true) {
            User user = authService.getUserById(userId);
            List<Movie> watchlist = watchService.getToWatchList(userId);
            List<WatchRecord> history = watchService.getWatchHistory(userId);

            io.printScreenHeader("Home" + c + "My Library", subscriptionMenuController.formatCompactStatusBar(user));
            io.println();
            io.printMenuOption("1", "My Watchlist (" + watchlist.size() + ")",
                    "Pick any saved title to play or remove");
            io.printMenuOption("2", "Watch History (" + history.size() + ")",
                    "Review past watches & ratings or rewatch");
            io.printMenuOption("0", s.back() + " Back to Home", null);

            io.println();
            int choice = io.readIntInRange("  Choose option: ", 0, 2);
            switch (choice) {
                case 1 -> movieExplorer.browseList(
                        userId,
                        "Home" + c + "My Library" + c + "Watchlist",
                        "Saved movies waiting for you - selecting a title lets you play or remove it.",
                        () -> watchService.getToWatchList(userId));
                case 2 -> showWatchHistory(userId);
                case 0 -> {
                    return;
                }
            }
        }
    }

    private void showWatchHistory(String userId) {
        ConsoleSymbols s = io.symbols();
        String c = " " + s.crumb() + " ";
        while (true) {
            User user = authService.getUserById(userId);
            List<WatchRecord> history = watchService.getWatchHistory(userId);
            io.printScreenHeader("Home" + c + "My Library" + c + "Watch History", subscriptionMenuController.formatCompactStatusBar(user));

            if (history.isEmpty()) {
                io.printInfo("You haven't watched any movies yet. Explore Discover to stream your first title!");
                io.pause();
                return;
            }

            io.printDivider();
            io.printf("  %-5s %-28s %-14s %-16s%n", "#", "Movie", "Watched On", "Your Rating");
            io.printDivider();
            for (int i = 0; i < history.size(); i++) {
                WatchRecord rec = history.get(i);
                String rateText = rec.rating() != null
                        ? io.theme().starRating(rec.rating())
                        : io.theme().dim("Unrated");
                io.printf("  %-5s %-28s %-14s %s%n",
                        "[" + (i + 1) + "]",
                        io.theme().truncate(rec.movieTitle(), 27),
                        rec.watchedAt(),
                        rateText);
            }
            io.printDivider();

            int pick = io.readIntInRange(
                    "\n  Select entry [1-" + history.size() + "] to inspect/rewatch, or [0] Back: ",
                    0, history.size());
            if (pick == 0) {
                return;
            }
            WatchRecord chosen = history.get(pick - 1);
            movieExplorer.openMovieDetail(userId, chosen.movieId(), "Home" + c + "My Library" + c + "History");
        }
    }

    private void settingsMenu(String userId) {
        ConsoleSymbols s = io.symbols();
        String c = " " + s.crumb() + " ";
        while (true) {
            User user = authService.getUserById(userId);
            io.printScreenHeader("Home" + c + "Account Settings", subscriptionMenuController.formatCompactStatusBar(user));

            io.println();
            io.printf("  %-14s %s (%s)%n", "Account:", user.getFullName(), user.getId());
            io.printf("  %-14s %s%n", "Username:", user.getUsername());
            io.printf("  %-14s %s%n", "Email:", user.getEmail());
            io.printDivider();

            io.println();
            io.printMenuOption("1", "Change Password", null);
            io.printMenuOption("2", "Change Username", null);
            io.printMenuOption("3", "Change Email", null);
            io.printMenuOption("0", s.back() + " Back to Home", null);

            io.println();
            int choice = io.readIntInRange("  Choose option: ", 0, 3);
            try {
                switch (choice) {
                    case 1 -> {
                        String current = io.readCancelablePassword("  Current password (or 'cancel'): ");
                        String updated = io.readCancelablePassword("  New password (8+ chars, 1 uppercase, 1 special): ");
                        authService.updatePassword(userId, current, updated);
                        io.printSuccess("Password updated.");
                    }
                    case 2 -> {
                        String newUsername = io.readCancelableNonBlank("  New username (or 'cancel'): ");
                        authService.updateUsername(userId, newUsername);
                        io.printSuccess("Username changed to '" + newUsername + "'.");
                    }
                    case 3 -> {
                        String newEmail = io.readCancelableNonBlank("  New email (@watchit.com, or 'cancel'): ");
                        authService.updateEmail(userId, newEmail);
                        io.printSuccess("Email updated to '" + newEmail + "'.");
                    }
                    case 0 -> {
                        return;
                    }
                }
            } catch (ConsoleIO.FormCancelledException e) {
                io.printInfo("Cancelled.");
            } catch (WatchItException ex) {
                io.printError(ex.getMessage());
            }
        }
    }
}
