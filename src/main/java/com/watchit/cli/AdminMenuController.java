package com.watchit.cli;

import com.watchit.domain.model.Account;
import com.watchit.domain.model.Admin;
import com.watchit.domain.model.CastMember;
import com.watchit.domain.model.Director;
import com.watchit.domain.model.Language;
import com.watchit.domain.model.Movie;
import com.watchit.domain.model.Plan;
import com.watchit.domain.model.PlanTier;
import com.watchit.domain.model.Series;
import com.watchit.domain.model.User;
import com.watchit.exception.WatchItException;
import com.watchit.service.AdminAnalyticsService;
import com.watchit.service.AuthService;
import com.watchit.service.MovieService;
import com.watchit.service.SeriesService;
import com.watchit.service.SubscriptionService;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Streamlined Admin Console featuring a live KPI header bar, visual analytics,
 * and numbered drill-down lists across Movies, Series, Users, and Plans.
 */
public final class AdminMenuController {
    private static final List<PlanTier> EDITABLE_TIERS = List.of(PlanTier.BASIC, PlanTier.STANDARD, PlanTier.PREMIUM);

    private final ConsoleIO io;
    private final AuthService authService;
    private final MovieService movieService;
    private final SeriesService seriesService;
    private final SubscriptionService subscriptionService;
    private final AdminAnalyticsService analyticsService;

    public AdminMenuController(
            ConsoleIO io,
            AuthService authService,
            MovieService movieService,
            SeriesService seriesService,
            SubscriptionService subscriptionService,
            AdminAnalyticsService analyticsService
    ) {
        this.io = Objects.requireNonNull(io);
        this.authService = Objects.requireNonNull(authService);
        this.movieService = Objects.requireNonNull(movieService);
        this.seriesService = Objects.requireNonNull(seriesService);
        this.subscriptionService = Objects.requireNonNull(subscriptionService);
        this.analyticsService = Objects.requireNonNull(analyticsService);
    }

    public void showMenu(Admin admin) {
        while (true) {
            AdminAnalyticsService.PlatformStats kpi = analyticsService.getPlatformStats();
            io.printScreenHeader("Admin Console", formatKpiBar(admin, kpi));

            io.println();
            io.printMenuOption("1", "Dashboard & Analytics", "Platform overview, charts & per-user engagement");
            io.printMenuOption("2", "Manage Movies (" + kpi.totalMovies() + ")", "Add, edit, cast/languages, or delete titles");
            io.printMenuOption("3", "Manage Series (" + kpi.totalSeries() + ")", "Create collections & attach/remove movies");
            io.printMenuOption("4", "Manage Users (" + kpi.totalUsers() + ")", "Inspect stats, create, modify, or delete accounts");
            io.printMenuOption("5", "Manage Subscription Plans", "Update pricing, quotas & benefits");
            io.printMenuOption("0", "Log Out", null);

            io.println();
            int choice = io.readIntInRange("  Choose option: ", 0, 5);
            try {
                switch (choice) {
                    case 1 -> analyticsHub(admin);
                    case 2 -> manageMoviesHub(admin);
                    case 3 -> manageSeriesHub(admin);
                    case 4 -> manageUsersHub(admin);
                    case 5 -> managePlansHub(admin);
                    case 0 -> {
                        io.printSuccess("Admin '" + admin.getUsername() + "' signed out.");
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

    // ------------------------------------------------------------------
    // 1. Analytics & Platform Dashboard
    // ------------------------------------------------------------------

    private void analyticsHub(Admin admin) {
        ConsoleSymbols s = io.symbols();
        String c = " " + s.crumb() + " ";
        while (true) {
            AdminAnalyticsService.PlatformStats stats = analyticsService.getPlatformStats();
            io.printScreenHeader("Admin" + c + "Dashboard & Analytics", formatKpiBar(admin, stats));
            printPlatformOverview(stats);

            io.println();
            io.printMenuOption("1", "View User Engagement Report", "Browse all users & drill into individual stats");
            io.printMenuOption("0", s.back() + " Back to Admin Console", null);

            int choice = io.readIntInRange("\n  Choose option: ", 0, 1);
            if (choice == 0) {
                return;
            }
            userEngagementDrillDown(admin);
        }
    }

    private void printPlatformOverview(AdminAnalyticsService.PlatformStats stats) {
        ConsoleTheme t = io.theme();
        ConsoleSymbols s = io.symbols();
        String sep = " " + s.dot() + " ";
        io.println();
        io.printf("  %-22s %d %s%s%d %s%n", "Accounts:",
                stats.totalUsers(), stats.totalUsers() == 1 ? "user" : "users",
                sep,
                stats.totalAdmins(), stats.totalAdmins() == 1 ? "admin" : "admins");
        io.printf("  %-22s %d %s%s%d series%n", "Catalog:",
                stats.totalMovies(), stats.totalMovies() == 1 ? "movie" : "movies",
                sep,
                stats.totalSeries());
        io.printf("  %-22s %,d total views (%d watch records)%n", "Streaming Volume:", stats.totalMovieViews(), stats.totalWatchRecords());
        io.printf("  %-22s %s%n", "Completed Revenue:", t.success(String.format("$%,.2f", stats.totalRevenue())));
        if (stats.mostWatchedMovie() != null) {
            io.printf("  %-22s %s (%,d views)%n", "Most Watched:",
                    t.highlight(stats.mostWatchedMovie().getTitle()), stats.mostWatchedMovie().getViews());
        }
        if (stats.highestRatedMovie() != null) {
            io.printf("  %-22s %s (IMDb %.1f)%n", "Highest Rated:",
                    t.highlight(stats.highestRatedMovie().getTitle()), stats.highestRatedMovie().getImdbScore());
        }

        io.println();
        io.println("  " + t.highlight("Subscriptions by Tier:"));
        long maxCount = stats.subscriptionsByTier().values().stream().mapToLong(Long::longValue).max().orElse(1L);
        for (Map.Entry<PlanTier, Long> entry : stats.subscriptionsByTier().entrySet()) {
            io.printf("    %-10s %s %d%n",
                    entry.getKey().getDisplayName(),
                    t.horizontalBar(entry.getValue(), maxCount, 18),
                    entry.getValue());
        }
        io.printDivider();
    }

    private void userEngagementDrillDown(Admin admin) {
        ConsoleSymbols s = io.symbols();
        String c = " " + s.crumb() + " ";
        while (true) {
            List<AdminAnalyticsService.UserStats> all = analyticsService.getAllUserStats();
            io.printScreenHeader("Admin" + c + "Analytics" + c + "User Engagement",
                    formatKpiBar(admin, analyticsService.getPlatformStats()));

            if (all.isEmpty()) {
                io.printInfo("No user accounts registered yet.");
                io.pause();
                return;
            }
            io.printDivider();
            io.printf("  %-5s %-15s %-10s %-8s %-10s %-12s %-10s%n",
                    "#", "Username", "Plan", "Watches", "Avg Rate", "Fav Genre", "Spend");
            io.printDivider();
            for (int i = 0; i < all.size(); i++) {
                AdminAnalyticsService.UserStats st = all.get(i);
                io.printf("  %-5s %-15s %-10s %-8d %-10s %-12s $%-9.2f%n",
                        "[" + (i + 1) + "]",
                        io.theme().truncate(st.user().getUsername(), 14),
                        st.currentTier().getDisplayName(),
                        st.totalWatches(),
                        st.averageRatingGiven() != null ? String.format("%.2f/5", st.averageRatingGiven()) : "--",
                        io.theme().truncate(st.favoriteGenre(), 11),
                        st.totalSpend());
            }
            io.printDivider();

            int pick = io.readIntInRange(
                    "\n  Select user [1-" + all.size() + "] for detailed stats, or [0] Back: ",
                    0, all.size());
            if (pick == 0) {
                return;
            }
            printUserStatsCard(all.get(pick - 1));
            io.pause();
        }
    }

    // ------------------------------------------------------------------
    // 2. Manage Movies (Numbered List -> Manage Single Movie)
    // ------------------------------------------------------------------

    private void manageMoviesHub(Admin admin) {
        ConsoleSymbols s = io.symbols();
        String c = " " + s.crumb() + " ";
        while (true) {
            List<Movie> movies = movieService.listAllMovies();
            io.printScreenHeader("Admin" + c + "Manage Movies", formatKpiBar(admin, analyticsService.getPlatformStats()));
            io.printNumberedMovieTable(movies, null);

            io.println();
            io.printMenuOption("A", "+ Add New Movie", "Guided movie creation wizard");
            if (!movies.isEmpty()) {
                io.printInfo("Or enter a row number [1-" + movies.size() + "] to edit, add cast/languages, or delete.");
            }
            io.printMenuOption("0", s.back() + " Back to Admin Console", null);

            String raw = io.readLine("\n  Selection: ");
            if (raw.equals("0")) {
                return;
            }
            if (raw.equalsIgnoreCase("a")) {
                try {
                    addMovieWizard();
                } catch (ConsoleIO.FormCancelledException e) {
                    io.printInfo("Add movie cancelled.");
                } catch (WatchItException ex) {
                    io.printError(ex.getMessage());
                }
                continue;
            }
            Integer index = tryParseRange(raw, 1, movies.size());
            if (index == null) {
                io.printError("Enter 'A' to add, a movie number [1-" + movies.size() + "], or '0' to go back.");
                continue;
            }
            manageSingleMovie(admin, movies.get(index - 1).getId());
        }
    }

    private void manageSingleMovie(Admin admin, String movieId) {
        ConsoleSymbols s = io.symbols();
        String c = " " + s.crumb() + " ";
        while (true) {
            Movie movie = movieService.getMovieById(movieId);
            io.printScreenHeader("Admin" + c + "Movies" + c + movie.getTitle(),
                    formatKpiBar(admin, analyticsService.getPlatformStats()));
            io.printMovieDetailCard(movie, false);

            io.println();
            io.printMenuOption("1", "Edit Movie Details", "Press Enter on any field to keep current value");
            io.printMenuOption("2", "Add Language", null);
            io.printMenuOption("3", "Add Cast Member", null);
            io.printMenuOption("4", "Delete Movie", "Permanently remove from catalog");
            io.printMenuOption("0", s.back() + " Back to Movies", null);

            int choice = io.readIntInRange("\n  Choose action: ", 0, 4);
            try {
                switch (choice) {
                    case 1 -> editMovieFlow(movie);
                    case 2 -> addLanguageFlow(movie.getId());
                    case 3 -> addCastFlow(movie.getId());
                    case 4 -> {
                        if (io.readYesNo("  Delete '" + movie.getTitle() + "' permanently?", false)) {
                            movieService.deleteMovie(movie.getId());
                            io.printSuccess("Movie deleted.");
                            return;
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

    private void addMovieWizard() {
        io.printSectionTitle("Add New Movie (type 'cancel' at any prompt to abort)");
        String title = io.readCancelableNonBlank("  Title: ");
        LocalDate releaseDate = io.readDate("  Release Date (yyyy-MM-dd): ");
        double duration = io.readDouble("  Duration (minutes): ", 1, 1000);
        double imdb = io.readDouble("  IMDb Score (0-10): ", 0, 10);
        String genre = io.readCancelableNonBlank("  Genre: ");
        double budget = io.readDouble("  Budget ($): ", 1, 10_000_000_000.0);
        double revenue = io.readDouble("  Box Office Revenue ($): ", 0, 50_000_000_000.0);
        String poster = io.readOptional("  Poster URL (optional): ");
        String country = io.readCancelableNonBlank("  Country: ");

        io.println("  --- Director Details ---");
        String dirFirst = io.readCancelableNonBlank("  Director First Name: ");
        String dirLast = io.readCancelableNonBlank("  Director Last Name: ");
        String dirNat = io.readCancelableNonBlank("  Director Nationality: ");
        LocalDate dirDob = io.readOptionalDate("  Director DOB (yyyy-MM-dd, optional): ");
        String dirGender = io.readOptional("  Director Gender (optional): ");
        String dirSocial = io.readOptional("  Director URL (optional): ");
        Director director = new Director(dirFirst, dirLast, dirNat, dirDob, dirGender, dirSocial);

        String langName = io.readCancelableNonBlank("  Primary Language: ");
        String langRegion = io.readOptional("  Language Region (optional): ");

        Movie created = movieService.addMovie(new MovieService.CreateMovieRequest(
                title, releaseDate, duration, imdb, genre, director,
                List.of(new Language(langName, true, langRegion)), List.of(), budget, revenue, poster, country
        ));
        io.printSuccess("Added '" + created.getTitle() + "' (" + created.getId() + ").");
    }

    private void editMovieFlow(Movie movie) {
        io.printSectionTitle("Edit '" + movie.getTitle() + "' (Enter = keep current, 'cancel' = abort)");
        String title = io.readOptional("  Title [" + movie.getTitle() + "]: ");
        LocalDate releaseDate = io.readOptionalDate("  Release Date [" + movie.getReleaseDate() + "]: ");
        Double duration = io.readOptionalDouble("  Duration [" + movie.getDurationMinutes() + "]: ", 1, 1000);
        Double imdb = io.readOptionalDouble("  IMDb Score [" + movie.getImdbScore() + "]: ", 0, 10);
        Double rate = io.readOptionalDouble("  User Rating [" + movie.getUserRating() + "] (0-5): ", 0, 5);
        String genre = io.readOptional("  Genre [" + movie.getGenre() + "]: ");
        Double budget = io.readOptionalDouble("  Budget [" + movie.getBudget() + "]: ", 1, 10_000_000_000.0);
        Double revenue = io.readOptionalDouble("  Revenue [" + movie.getRevenue() + "]: ", 0, 50_000_000_000.0);
        String poster = io.readOptional("  Poster URL [" + movie.getPosterUrl() + "]: ");
        String country = io.readOptional("  Country [" + movie.getCountry() + "]: ");

        movieService.updateMovie(movie.getId(), new MovieService.UpdateMovieRequest(
                title, releaseDate, duration, imdb, rate, genre, budget, revenue, poster, country
        ));
        io.printSuccess("Movie details saved.");
    }

    private void addLanguageFlow(String movieId) {
        String langName = io.readCancelableNonBlank("  Language Name: ");
        boolean original = io.readYesNo("  Original language?", false);
        String region = io.readOptional("  Region (optional): ");
        movieService.addLanguage(movieId, new Language(langName, original, region));
        io.printSuccess("Language '" + langName + "' added.");
    }

    private void addCastFlow(String movieId) {
        String first = io.readCancelableNonBlank("  Actor First Name: ");
        String last = io.readCancelableNonBlank("  Actor Last Name: ");
        LocalDate dob = io.readOptionalDate("  Date of Birth (yyyy-MM-dd, optional): ");
        String gender = io.readOptional("  Gender (optional): ");
        String nationality = io.readCancelableNonBlank("  Nationality: ");
        CastMember member = new CastMember(first, last, dob, gender, nationality);
        String award = io.readOptional("  Notable Award (optional): ");
        if (award != null) {
            member.addAward(award);
        }
        movieService.addCastMember(movieId, member);
        io.printSuccess("Cast member '" + member.getFullName() + "' added.");
    }

    // ------------------------------------------------------------------
    // 3. Manage Series (Numbered Drill-down)
    // ------------------------------------------------------------------

    private void manageSeriesHub(Admin admin) {
        ConsoleSymbols s = io.symbols();
        String c = " " + s.crumb() + " ";
        while (true) {
            List<Series> allSeries = seriesService.listAllSeries();
            io.printScreenHeader("Admin" + c + "Manage Series", formatKpiBar(admin, analyticsService.getPlatformStats()));

            if (allSeries.isEmpty()) {
                io.printInfo("No series created yet.");
            } else {
                io.printDivider();
                io.printf("  %-5s %-30s %-12s %-8s%n", "#", "Series Name", "Released", "Movies");
                io.printDivider();
                for (int i = 0; i < allSeries.size(); i++) {
                    Series ser = allSeries.get(i);
                    io.printf("  %-5s %-30s %-12s %-8d%n",
                            "[" + (i + 1) + "]",
                            io.theme().truncate(ser.getName(), 29),
                            ser.getReleaseDate(),
                            ser.getMovieCount());
                }
                io.printDivider();
            }

            io.println();
            io.printMenuOption("A", "+ Create New Series", null);
            if (!allSeries.isEmpty()) {
                io.printInfo("Or enter [1-" + allSeries.size() + "] to manage movies in a series.");
            }
            io.printMenuOption("0", s.back() + " Back to Admin Console", null);

            String raw = io.readLine("\n  Selection: ");
            if (raw.equals("0")) {
                return;
            }
            if (raw.equalsIgnoreCase("a")) {
                try {
                    String name = io.readCancelableNonBlank("  Series Name: ");
                    String desc = io.readOptional("  Description (optional): ");
                    LocalDate date = io.readDate("  Release Date (yyyy-MM-dd): ");
                    Series created = seriesService.createSeries(name, desc, date);
                    io.printSuccess("Created series '" + created.getName() + "' (" + created.getId() + ").");
                } catch (ConsoleIO.FormCancelledException e) {
                    io.printInfo("Cancelled.");
                } catch (WatchItException ex) {
                    io.printError(ex.getMessage());
                }
                continue;
            }
            Integer idx = tryParseRange(raw, 1, allSeries.size());
            if (idx == null) {
                io.printError("Enter 'A', a series number [1-" + allSeries.size() + "], or '0'.");
                continue;
            }
            manageSingleSeries(admin, allSeries.get(idx - 1).getId());
        }
    }

    private void manageSingleSeries(Admin admin, String seriesId) {
        ConsoleSymbols s = io.symbols();
        String c = " " + s.crumb() + " ";
        while (true) {
            SeriesService.SeriesDetails details = seriesService.getSeriesDetails(seriesId);
            io.printScreenHeader("Admin" + c + "Series" + c + details.series().getName(),
                    formatKpiBar(admin, analyticsService.getPlatformStats()));
            io.printInfo(details.series().getDescription());
            io.printNumberedMovieTable(details.movies(), null);

            io.println();
            io.printMenuOption("1", "+ Add Movie to Series", "Pick from catalog by number");
            if (!details.movies().isEmpty()) {
                io.printMenuOption("2", "- Remove Movie from Series", null);
            }
            io.printMenuOption("3", "Delete Series", null);
            io.printMenuOption("0", s.back() + " Back to Series", null);

            int choice = io.readIntInRange("\n  Choose action: ", 0, 3);
            try {
                switch (choice) {
                    case 1 -> {
                        List<Movie> catalog = movieService.listAllMovies();
                        io.printNumberedMovieTable(catalog, null);
                        if (!catalog.isEmpty()) {
                            int pick = io.readIntInRange("  Pick movie [1-" + catalog.size() + "] or [0] Cancel: ", 0, catalog.size());
                            if (pick > 0) {
                                Movie m = catalog.get(pick - 1);
                                seriesService.addMovieToSeries(seriesId, m.getId());
                                io.printSuccess("Added '" + m.getTitle() + "' to series.");
                            }
                        }
                    }
                    case 2 -> {
                        if (!details.movies().isEmpty()) {
                            int pick = io.readIntInRange("  Pick movie [1-" + details.movies().size() + "] to remove, or [0] Cancel: ",
                                    0, details.movies().size());
                            if (pick > 0) {
                                Movie m = details.movies().get(pick - 1);
                                seriesService.removeMovieFromSeries(seriesId, m.getId());
                                io.printSuccess("Removed '" + m.getTitle() + "' from series.");
                            }
                        }
                    }
                    case 3 -> {
                        if (io.readYesNo("  Delete series '" + details.series().getName() + "'?", false)) {
                            seriesService.deleteSeries(seriesId);
                            io.printSuccess("Series deleted.");
                            return;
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

    // ------------------------------------------------------------------
    // 4. Manage Users (Numbered Drill-down)
    // ------------------------------------------------------------------

    private void manageUsersHub(Admin admin) {
        ConsoleSymbols s = io.symbols();
        String c = " " + s.crumb() + " ";
        while (true) {
            List<User> users = authService.listAllUsers();
            io.printScreenHeader("Admin" + c + "Manage Users", formatKpiBar(admin, analyticsService.getPlatformStats()));

            if (users.isEmpty()) {
                io.printInfo("No user accounts registered.");
            } else {
                io.printDivider();
                io.printf("  %-5s %-10s %-16s %-13s %-21s %-9s%n",
                        "#", "ID", "Name", "Username", "Email", "Plan");
                io.printDivider();
                for (int i = 0; i < users.size(); i++) {
                    User u = users.get(i);
                    io.printf("  %-5s %-10s %-16s %-13s %-21s %-9s%n",
                            "[" + (i + 1) + "]",
                            u.getId(),
                            io.theme().truncate(u.getFullName(), 15),
                            io.theme().truncate(u.getUsername(), 12),
                            io.theme().truncate(u.getEmail(), 20),
                            u.getSubscription().getPlanTier().getDisplayName());
                }
                io.printDivider();
            }

            io.println();
            io.printMenuOption("A", "+ Create New Account", "Register a User or Admin");
            if (!users.isEmpty()) {
                io.printInfo("Or enter [1-" + users.size() + "] to view stats, edit, or delete a user.");
            }
            io.printMenuOption("0", s.back() + " Back to Admin Console", null);

            String raw = io.readLine("\n  Selection: ");
            if (raw.equals("0")) {
                return;
            }
            if (raw.equalsIgnoreCase("a")) {
                try {
                    createAccountFlow();
                } catch (ConsoleIO.FormCancelledException e) {
                    io.printInfo("Cancelled.");
                } catch (WatchItException ex) {
                    io.printError(ex.getMessage());
                }
                continue;
            }
            Integer idx = tryParseRange(raw, 1, users.size());
            if (idx == null) {
                io.printError("Enter 'A', a user number [1-" + users.size() + "], or '0'.");
                continue;
            }
            manageSingleUser(admin, users.get(idx - 1).getId());
        }
    }

    private void manageSingleUser(Admin admin, String userId) {
        ConsoleSymbols s = io.symbols();
        String c = " " + s.crumb() + " ";
        while (true) {
            AdminAnalyticsService.UserStats stats = analyticsService.getUserStats(userId);
            User user = stats.user();
            io.printScreenHeader("Admin" + c + "Users" + c + user.getUsername(),
                    formatKpiBar(admin, analyticsService.getPlatformStats()));
            printUserStatsCard(stats);

            io.println();
            io.printMenuOption("1", "Modify User Details", "Name, username, email, or reset password");
            io.printMenuOption("2", "Delete User Account", "Permanently remove user");
            io.printMenuOption("0", s.back() + " Back to Users", null);

            int choice = io.readIntInRange("\n  Choose action: ", 0, 2);
            try {
                switch (choice) {
                    case 1 -> {
                        io.printSectionTitle("Modify " + user.getUsername() + " (Enter = keep current, 'cancel' = abort)");
                        String first = io.readOptional("  First name [" + user.getFirstName() + "]: ");
                        String last = io.readOptional("  Last name [" + user.getLastName() + "]: ");
                        String username = io.readOptional("  Username [" + user.getUsername() + "]: ");
                        String email = io.readOptional("  Email [" + user.getEmail() + "]: ");
                        String pw = io.readOptional("  Reset Password [unchanged]: ");
                        authService.adminUpdateUser(userId, first, last, username, email, pw);
                        io.printSuccess("User updated.");
                    }
                    case 2 -> {
                        if (io.readYesNo("  Delete user '" + user.getUsername() + "' permanently?", false)) {
                            authService.deleteUser(userId);
                            io.printSuccess("User deleted.");
                            return;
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

    private void createAccountFlow() {
        io.printSectionTitle("Create New Account (type 'cancel' to abort)");
        String first = io.readCancelableNonBlank("  First Name: ");
        String last = io.readCancelableNonBlank("  Last Name: ");
        String username = io.readCancelableNonBlank("  Username: ");
        String email = io.readCancelableNonBlank("  Email (@watchit.com or @watchit.admin.com): ");
        String password = io.readCancelablePassword("  Password (8+ chars, 1 uppercase, 1 special): ");
        Account created = authService.signUp(first, last, username, password, email);
        io.printSuccess("Created " + created.getRole() + " '" + created.getUsername() + "' (" + created.getId() + ").");
    }

    // ------------------------------------------------------------------
    // 5. Manage Subscription Plans
    // ------------------------------------------------------------------

    private void managePlansHub(Admin admin) {
        ConsoleSymbols s = io.symbols();
        String c = " " + s.crumb() + " ";
        while (true) {
            io.printScreenHeader("Admin" + c + "Manage Plans", formatKpiBar(admin, analyticsService.getPlatformStats()));
            io.printPlansTable(subscriptionService.getAllPlans(), null);

            io.println();
            for (int i = 0; i < EDITABLE_TIERS.size(); i++) {
                io.printMenuOption(String.valueOf(i + 1), "Edit " + EDITABLE_TIERS.get(i).getDisplayName() + " Plan", null);
            }
            io.printMenuOption("0", s.back() + " Back to Admin Console", null);

            int pick = io.readIntInRange("\n  Select plan to edit [0-3]: ", 0, 3);
            if (pick == 0) {
                return;
            }
            PlanTier tier = EDITABLE_TIERS.get(pick - 1);
            Plan existing = subscriptionService.getPlan(tier);
            try {
                io.printSectionTitle("Edit " + tier.getDisplayName() + " Plan (Enter = keep current, 'cancel' = abort)");
                Integer maxMovies = io.readOptionalInt("  Max Movies/Month [" + existing.getMaxMoviesPerMonth() + "]: ", 0, 1000);
                Double price = io.readOptionalDouble("  Monthly Price [" + existing.getMonthlyPrice() + "]: ", 0, 10000);
                String resolution = io.readOptional("  Resolution [" + existing.getResolution() + "]: ");
                Integer devices = io.readOptionalInt("  Device Access [" + existing.getDeviceAccess() + "]: ", 0, 100);
                Integer family = io.readOptionalInt("  Family Sharing [" + existing.getFamilySharing() + "]: ", 0, 50);
                String benefit = io.readOptional("  Additional Benefit [" + existing.getAdditionalBenefit() + "]: ");

                subscriptionService.updatePlan(admin, tier, new SubscriptionService.PlanUpdateRequest(
                        maxMovies, price, resolution, devices, family, benefit
                ));
                io.printSuccess("Updated " + tier.getDisplayName() + " plan.");
            } catch (ConsoleIO.FormCancelledException e) {
                io.printInfo("Cancelled.");
            } catch (WatchItException ex) {
                io.printError(ex.getMessage());
            }
        }
    }

    private void printUserStatsCard(AdminAnalyticsService.UserStats s) {
        String sep = " " + io.symbols().dot() + " ";
        io.println();
        io.printf("  %-22s %s (%s)%n", "User:", s.user().getFullName(), s.user().getId());
        io.printf("  %-22s %s%s%s%n", "Contact:", s.user().getUsername(), sep, s.user().getEmail());
        io.printf("  %-22s %s%sQuota %s%n", "Subscription:",
                s.currentTier().getDisplayName(),
                sep,
                io.theme().progressBar(s.moviesWatchedThisCycle(), s.monthlyQuota(), 12));
        io.printf("  %-22s %d total (%d unique)%n", "Movies Watched:", s.totalWatches(), s.uniqueMoviesWatched());
        io.printf("  %-22s %s%n", "Average Rating:",
                s.averageRatingGiven() != null ? io.theme().starRating(s.averageRatingGiven()) : "No ratings yet");
        io.printf("  %-22s %s%n", "Favorite Genre:", s.favoriteGenre());
        io.printf("  %-22s %d saved%n", "Watchlist:", s.toWatchCount());
        io.printf("  %-22s $%,.2f%n", "Lifetime Spend:", s.totalSpend());
        io.printDivider();
    }

    private String formatKpiBar(Admin admin, AdminAnalyticsService.PlatformStats stats) {
        ConsoleTheme t = io.theme();
        String pipe = t.dim(" " + io.symbols().pipe() + " ");
        return t.badge("ADMIN") + " " + t.highlight(admin.getUsername())
                + pipe + t.dim("Users: ") + stats.totalUsers()
                + pipe + t.dim("Movies: ") + stats.totalMovies()
                + pipe + t.dim("Views: ") + stats.totalMovieViews()
                + pipe + t.dim("Rev: ") + t.success(String.format("$%.2f", stats.totalRevenue()));
    }

    private Integer tryParseRange(String raw, int min, int max) {
        if (max < min) {
            return null;
        }
        try {
            int parsed = Integer.parseInt(raw.trim());
            return (parsed >= min && parsed <= max) ? parsed : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
