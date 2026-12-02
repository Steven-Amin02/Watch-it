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

import java.util.List;
import java.util.Objects;

/**
 * Interactive menu controller for authenticated standard Users.
 */
public final class UserMenuController {
    private static final int RECENT_DAYS_WINDOW = 10;
    private static final int DEFAULT_RECOMMENDATION_LIMIT = 5;

    private final ConsoleIO io;
    private final AuthService authService;
    private final MovieService movieService;
    private final SeriesService seriesService;
    private final DiscoveryService discoveryService;
    private final WatchService watchService;
    private final SubscriptionMenuController subscriptionMenuController;

    public UserMenuController(
            ConsoleIO io,
            AuthService authService,
            MovieService movieService,
            SeriesService seriesService,
            DiscoveryService discoveryService,
            WatchService watchService,
            SubscriptionMenuController subscriptionMenuController
    ) {
        this.io = Objects.requireNonNull(io);
        this.authService = Objects.requireNonNull(authService);
        this.movieService = Objects.requireNonNull(movieService);
        this.seriesService = Objects.requireNonNull(seriesService);
        this.discoveryService = Objects.requireNonNull(discoveryService);
        this.watchService = Objects.requireNonNull(watchService);
        this.subscriptionMenuController = Objects.requireNonNull(subscriptionMenuController);
    }

    public void showMenu(User loggedInUser) {
        String userId = loggedInUser.getId();
        io.printHeader("Welcome back, " + loggedInUser.getFullName() + " (" + loggedInUser.getId() + ")");
        subscriptionMenuController.printStatusBanner(userId);

        while (true) {
            User currentUser = authService.getUserById(userId);
            io.printHeader("User Menu [" + currentUser.getUsername() + "]");
            io.println("1.  View Personalized Recommendations");
            io.println("2.  Browse All Movies & Inspect Details");
            io.println("3.  Recently Released Movies (Last " + RECENT_DAYS_WINDOW + " Days)");
            io.println("4.  Search Movies");
            io.println("5.  Sort Movies");
            io.println("6.  Watch a Movie");
            io.println("7.  View Watch History");
            io.println("8.  Manage To-Watch List");
            io.println("9.  Browse Movie Series");
            io.println("10. Manage Subscription & Billing");
            io.println("11. Account Settings");
            io.println("0.  Log Out");

            int choice = io.readIntInRange("Select an option: ", 0, 11);
            try {
                switch (choice) {
                    case 1 -> showRecommendations(userId);
                    case 2 -> browseMovies();
                    case 3 -> showRecentMovies();
                    case 4 -> searchMovies();
                    case 5 -> sortMovies();
                    case 6 -> watchMovie(userId);
                    case 7 -> showWatchHistory(userId);
                    case 8 -> manageToWatchList(userId);
                    case 9 -> browseSeries();
                    case 10 -> subscriptionMenuController.showMenu(currentUser);
                    case 11 -> settingsMenu(userId);
                    case 0 -> {
                        io.printSuccess("Logged out.");
                        return;
                    }
                }
            } catch (WatchItException ex) {
                io.printError(ex.getMessage());
            }
        }
    }

    private void showRecommendations(String userId) {
        DiscoveryService.RecommendationResult result =
                discoveryService.recommendForUser(userId, DEFAULT_RECOMMENDATION_LIMIT);
        if (result.fallbackPopular()) {
            io.println("Top Picks for You (based on popular & highest-rated titles):");
        } else {
            io.println("Recommended for You (based on your watch history):");
        }
        io.printMovieTable(result.movies());
    }

    private void browseMovies() {
        List<Movie> movies = movieService.listAllMovies();
        io.printMovieTable(movies);
        if (movies.isEmpty()) {
            return;
        }
        String query = io.readOptional("Enter a Movie ID or Title to view full details (or press Enter to go back): ");
        if (query != null) {
            movieService.findByIdOrTitle(query)
                    .ifPresentOrElse(io::printMovieDetails, () -> io.printWarning("Movie not found: " + query));
        }
    }

    private void showRecentMovies() {
        List<Movie> recent = movieService.getRecentlyReleasedMovies(RECENT_DAYS_WINDOW);
        io.println("Movies released in the last " + RECENT_DAYS_WINDOW + " days:");
        io.printMovieTable(recent);
    }

    private void searchMovies() {
        io.println("Search by:");
        io.println("1. Title");
        io.println("2. Genre");
        io.println("3. Director");
        io.println("4. Actor / Cast");
        io.println("5. Language");
        io.println("0. Back");

        int option = io.readIntInRange("Select search filter: ", 0, 5);
        if (option == 0) {
            return;
        }
        String query = io.readNonBlank("Search term: ");
        List<Movie> results = switch (option) {
            case 1 -> discoveryService.searchByTitle(query);
            case 2 -> discoveryService.searchByGenre(query);
            case 3 -> discoveryService.searchByDirector(query);
            case 4 -> discoveryService.searchByActor(query);
            case 5 -> discoveryService.searchByLanguage(query);
            default -> List.of();
        };
        io.printMovieTable(results);
    }

    private void sortMovies() {
        io.println("Sort by:");
        io.println("1. User Rating");
        io.println("2. IMDb Score");
        io.println("3. Views");
        io.println("4. Release Date");
        io.println("5. Title");
        io.println("0. Back");

        int fieldChoice = io.readIntInRange("Select sort field: ", 0, 5);
        if (fieldChoice == 0) {
            return;
        }
        io.println("Order: [1] High to Low (DESC)  [2] Low to High (ASC)");
        int dirChoice = io.readIntInRange("Select order: ", 1, 2);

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

        io.printMovieTable(discoveryService.sortMovies(sortBy, direction));
    }

    private void watchMovie(String userId) {
        io.printMovieTable(movieService.listAllMovies());
        String movieQuery = io.readNonBlank("Enter Movie ID or Title to watch: ");
        Integer rating = io.readOptionalInt("Optional rating (1-5, press Enter to skip): ", 1, 5);

        WatchService.WatchResult result = watchService.watchMovie(userId, movieQuery, rating);
        io.printSuccess("Now playing '" + result.movie().getTitle() + "'! Watch recorded (" + result.record().id() + ").");
        io.printf("Monthly usage: %d watched, %d remaining.%n",
                result.moviesWatchedThisCycle(), result.moviesRemaining());
        if (result.reminderMessage() != null) {
            io.printWarning(result.reminderMessage());
        }
    }

    private void showWatchHistory(String userId) {
        List<WatchRecord> history = watchService.getWatchHistory(userId);
        if (history.isEmpty()) {
            io.println("You have not watched any movies yet.");
            return;
        }
        io.printDivider();
        io.printf("%-12s %-28s %-14s %-10s%n", "Record ID", "Movie", "Watched Date", "Rating");
        io.printDivider();
        for (WatchRecord record : history) {
            io.printf("%-12s %-28s %-14s %-10s%n",
                    record.id(),
                    record.movieTitle(),
                    record.watchedAt(),
                    record.rating() != null ? record.rating() + " / 5" : "Unrated");
        }
        io.printDivider();
    }

    private void manageToWatchList(String userId) {
        while (true) {
            io.printHeader("To-Watch List");
            List<Movie> list = watchService.getToWatchList(userId);
            io.printMovieTable(list);
            io.println("1. Add Movie to To-Watch List");
            io.println("2. Remove Movie from To-Watch List");
            io.println("0. Back");

            int choice = io.readIntInRange("Select an option: ", 0, 2);
            try {
                switch (choice) {
                    case 1 -> {
                        io.printMovieTable(movieService.listAllMovies());
                        String query = io.readNonBlank("Enter Movie ID or Title to add: ");
                        Movie added = watchService.addToWatchList(userId, query);
                        io.printSuccess("Added '" + added.getTitle() + "' to your To-Watch list.");
                    }
                    case 2 -> {
                        String query = io.readNonBlank("Enter Movie ID or Title to remove: ");
                        boolean removed = watchService.removeFromWatchList(userId, query);
                        if (removed) {
                            io.printSuccess("Removed from your To-Watch list.");
                        } else {
                            io.printWarning("That movie was not in your To-Watch list.");
                        }
                    }
                    case 0 -> {
                        return;
                    }
                }
            } catch (WatchItException ex) {
                io.printError(ex.getMessage());
            }
        }
    }

    private void browseSeries() {
        List<Series> seriesList = seriesService.listAllSeries();
        if (seriesList.isEmpty()) {
            io.println("No movie series available.");
            return;
        }
        io.printDivider();
        io.printf("%-10s %-30s %-12s %-10s%n", "ID", "Series Name", "Released", "Movies");
        io.printDivider();
        for (Series series : seriesList) {
            io.printf("%-10s %-30s %-12s %-10d%n",
                    series.getId(), series.getName(), series.getReleaseDate(), series.getMovieCount());
        }
        io.printDivider();

        String seriesId = io.readOptional("Enter Series ID to inspect movies (or press Enter to go back): ");
        if (seriesId != null) {
            SeriesService.SeriesDetails details = seriesService.getSeriesDetails(seriesId);
            io.println("Series: " + details.series().getName());
            io.println("Description: " + details.series().getDescription());
            io.printMovieTable(details.movies());
        }
    }

    private void settingsMenu(String userId) {
        while (true) {
            io.printHeader("Account Settings");
            io.println("1. Change Password");
            io.println("2. Change Username");
            io.println("3. Change Email");
            io.println("0. Back");

            int choice = io.readIntInRange("Select an option: ", 0, 3);
            try {
                switch (choice) {
                    case 1 -> {
                        String current = io.readNonBlank("Current password: ");
                        String updated = io.readNonBlank("New password (8+ chars, 1 uppercase, 1 special char): ");
                        authService.updatePassword(userId, current, updated);
                        io.printSuccess("Password updated successfully.");
                    }
                    case 2 -> {
                        String newUsername = io.readNonBlank("New username: ");
                        authService.updateUsername(userId, newUsername);
                        io.printSuccess("Username updated successfully.");
                    }
                    case 3 -> {
                        String newEmail = io.readNonBlank("New email (@watchit.com): ");
                        authService.updateEmail(userId, newEmail);
                        io.printSuccess("Email updated successfully.");
                    }
                    case 0 -> {
                        return;
                    }
                }
            } catch (WatchItException ex) {
                io.printError(ex.getMessage());
            }
        }
    }
}
