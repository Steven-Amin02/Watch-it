package com.watchit.cli;

import com.watchit.domain.model.Movie;
import com.watchit.domain.model.User;
import com.watchit.exception.SubscriptionException;
import com.watchit.exception.WatchItException;
import com.watchit.service.AuthService;
import com.watchit.service.MovieService;
import com.watchit.service.SubscriptionService;
import com.watchit.service.WatchService;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Unified interactive Movie List -> Detail Card -> Play / Watchlist action flow.
 * Eliminates dead-end tables and eliminates manual Movie ID typing across the entire app.
 */
public final class MovieExplorerController {
    private final ConsoleIO io;
    private final AuthService authService;
    private final MovieService movieService;
    private final WatchService watchService;
    private final SubscriptionService subscriptionService;
    private final SubscriptionMenuController subscriptionMenuController;

    public MovieExplorerController(
            ConsoleIO io,
            AuthService authService,
            MovieService movieService,
            WatchService watchService,
            SubscriptionService subscriptionService,
            SubscriptionMenuController subscriptionMenuController
    ) {
        this.io = Objects.requireNonNull(io);
        this.authService = Objects.requireNonNull(authService);
        this.movieService = Objects.requireNonNull(movieService);
        this.watchService = Objects.requireNonNull(watchService);
        this.subscriptionService = Objects.requireNonNull(subscriptionService);
        this.subscriptionMenuController = Objects.requireNonNull(subscriptionMenuController);
    }

    /**
     * Renders a numbered movie list and lets the user pick any row to inspect, play, or toggle watchlist.
     */
    public void browseList(String userId, String breadcrumb, String subtitle, Supplier<List<Movie>> movieSupplier) {
        while (true) {
            User user = authService.getUserById(userId);
            List<Movie> movies = movieSupplier.get();
            Set<String> watchlist = new HashSet<>(user.getToWatchMovieIds());

            io.printScreenHeader(breadcrumb, subscriptionMenuController.formatCompactStatusBar(user));
            if (subtitle != null && !subtitle.isBlank()) {
                io.printInfo(subtitle);
            }
            io.printNumberedMovieTable(movies, watchlist);

            if (movies.isEmpty()) {
                io.pause();
                return;
            }

            io.println();
            int selection = io.readIntInRange(
                    "  Select movie [1-" + movies.size() + "] to inspect/play, or [0] Back: ",
                    0,
                    movies.size()
            );
            if (selection == 0) {
                return;
            }
            Movie selected = movies.get(selection - 1);
            openMovieDetail(userId, selected.getId(), breadcrumb);
        }
    }

    /**
     * Opens a rich movie detail view with inline Play, Watchlist toggle, and subscription recovery.
     */
    public void openMovieDetail(String userId, String movieId, String parentBreadcrumb) {
        ConsoleSymbols s = io.symbols();
        while (true) {
            User user = authService.getUserById(userId);
            Movie movie = movieService.getMovieById(movieId);
            boolean inWatchlist = user.getToWatchMovieIds().contains(movie.getId());

            io.printScreenHeader(parentBreadcrumb + " " + s.crumb() + " " + movie.getTitle(),
                    subscriptionMenuController.formatCompactStatusBar(user));
            io.printMovieDetailCard(movie, inWatchlist);

            io.println();
            io.printMenuOption("1", s.play() + " Play Movie", "Stream now & optionally rate");
            io.printMenuOption("2",
                    inWatchlist ? "- Remove from My Watchlist" : "+ Add to My Watchlist",
                    inWatchlist ? "Currently saved in your watchlist" : "Save to watch later");
            io.printMenuOption("0", s.back() + " Back", null);

            io.println();
            int choice = io.readIntInRange("  Choose action: ", 0, 2);
            try {
                switch (choice) {
                    case 1 -> handlePlayFlow(userId, movie);
                    case 2 -> {
                        if (inWatchlist) {
                            watchService.removeFromWatchList(userId, movie.getId());
                            io.printSuccess("Removed '" + movie.getTitle() + "' from your Watchlist.");
                        } else {
                            watchService.addToWatchList(userId, movie.getId());
                            io.printSuccess("Saved '" + movie.getTitle() + "' to your Watchlist.");
                        }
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

    private void handlePlayFlow(String userId, Movie movie) {
        SubscriptionService.SubscriptionStatusReport status = subscriptionService.checkStatus(userId);

        if (!status.active() || status.moviesRemaining() <= 0) {
            if (!status.tier().isPaidPlan()) {
                io.printWarning("You need an active subscription plan to stream '" + movie.getTitle() + "'.");
            } else if (status.expired()) {
                io.printWarning("Your " + status.tier().getDisplayName() + " plan expired on " + status.expirationDate() + ".");
            } else {
                io.printWarning("Monthly quota reached (" + status.moviesWatched() + "/" + status.plan().getMaxMoviesPerMonth() + " movies).");
            }

            boolean wantsCheckout = io.readYesNo("  Subscribe or upgrade now to watch '" + movie.getTitle() + "'?", true);
            if (!wantsCheckout) {
                return;
            }
            boolean activated = subscriptionMenuController.quickCheckoutFlow(userId);
            if (!activated) {
                return;
            }
            // Refresh status after successful checkout
            status = subscriptionService.checkStatus(userId);
            if (!status.active() || status.moviesRemaining() <= 0) {
                return;
            }
        }

        ConsoleTheme t = io.theme();
        ConsoleSymbols s = io.symbols();
        String sep = " " + s.dot() + " ";
        io.println();
        io.println("  " + t.brand(s.play() + " Now Playing:") + " " + t.highlight(movie.getTitle())
                + t.dim(" (" + String.format("%.0f min", movie.getDurationMinutes()) + sep + status.plan().getResolution() + ")"));
        Integer rating = io.readOptionalInt("  Rate this movie (1-5 " + s.starFull() + ", or press Enter to skip): ", 1, 5);

        try {
            WatchService.WatchResult result = watchService.watchMovie(userId, movie.getId(), rating);
            io.printSuccess("Finished '" + result.movie().getTitle() + "'" + sep + "Recorded as " + result.record().id()
                    + (rating != null ? " (" + t.starRating(rating) + ")" : ""));
            int total = result.moviesWatchedThisCycle() + result.moviesRemaining();
            io.println("  Updated Quota: " + t.progressBar(result.moviesWatchedThisCycle(), total, 14)
                    + t.dim(" (" + result.moviesRemaining() + " left this cycle)"));
            if (result.reminderMessage() != null) {
                io.printWarning(result.reminderMessage());
            }
            io.pause();
        } catch (SubscriptionException ex) {
            io.printError(ex.getMessage());
        }
    }
}
