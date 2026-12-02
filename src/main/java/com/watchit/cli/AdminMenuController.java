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
import java.util.Objects;

/**
 * Interactive administration menu operating on the shared domain repositories via services.
 */
public final class AdminMenuController {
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
            io.printHeader("Admin Console [" + admin.getUsername() + " | " + admin.getId() + "]");
            io.println("1. Manage Users");
            io.println("2. Manage Movies");
            io.println("3. Manage Series");
            io.println("4. Manage Subscription Plans");
            io.println("5. Analytics & Reports");
            io.println("0. Log Out");

            int choice = io.readIntInRange("Select an option: ", 0, 5);
            try {
                switch (choice) {
                    case 1 -> manageUsersMenu();
                    case 2 -> manageMoviesMenu();
                    case 3 -> manageSeriesMenu();
                    case 4 -> managePlansMenu(admin);
                    case 5 -> analyticsMenu();
                    case 0 -> {
                        io.printSuccess("Admin logged out.");
                        return;
                    }
                }
            } catch (WatchItException ex) {
                io.printError(ex.getMessage());
            }
        }
    }

    private void manageUsersMenu() {
        while (true) {
            io.printHeader("Manage Users");
            io.println("1. List All Users");
            io.println("2. Create New Account");
            io.println("3. Modify User");
            io.println("4. Delete User");
            io.println("0. Back");

            int choice = io.readIntInRange("Select an option: ", 0, 4);
            try {
                switch (choice) {
                    case 1 -> printUsersTable(authService.listAllUsers());
                    case 2 -> createAccountFlow();
                    case 3 -> modifyUserFlow();
                    case 4 -> {
                        printUsersTable(authService.listAllUsers());
                        String target = io.readNonBlank("Enter User ID or Username to delete: ");
                        if (io.readYesNo("Confirm deletion of '" + target + "'? (y/n): ")) {
                            authService.deleteUser(target);
                            io.printSuccess("User deleted.");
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

    private void createAccountFlow() {
        String first = io.readNonBlank("First name: ");
        String last = io.readNonBlank("Last name: ");
        String username = io.readNonBlank("Username: ");
        String email = io.readNonBlank("Email (@watchit.com or @watchit.admin.com): ");
        String password = io.readNonBlank("Password (8+ chars, 1 uppercase, 1 special char): ");
        Account created = authService.signUp(first, last, username, password, email);
        io.printSuccess("Created " + created.getRole() + " account with ID: " + created.getId());
    }

    private void modifyUserFlow() {
        printUsersTable(authService.listAllUsers());
        String query = io.readNonBlank("Enter User ID or Username to modify: ");
        User target = authService.findUserByIdOrUsername(query).orElse(null);
        if (target == null) {
            io.printWarning("User not found: " + query);
            return;
        }
        io.println("Leave any field blank to keep the existing value.");
        String first = io.readOptional("First name [" + target.getFirstName() + "]: ");
        String last = io.readOptional("Last name [" + target.getLastName() + "]: ");
        String username = io.readOptional("Username [" + target.getUsername() + "]: ");
        String email = io.readOptional("Email [" + target.getEmail() + "]: ");
        String password = io.readOptional("New Password [unchanged]: ");

        User updated = authService.adminUpdateUser(target.getId(), first, last, username, email, password);
        io.printSuccess("Updated user " + updated.getUsername() + " (" + updated.getId() + ").");
    }

    private void manageMoviesMenu() {
        while (true) {
            io.printHeader("Manage Movies");
            io.println("1. List All Movies");
            io.println("2. Add Movie");
            io.println("3. Update Movie");
            io.println("4. Add Language to Movie");
            io.println("5. Add Cast Member to Movie");
            io.println("6. Delete Movie");
            io.println("0. Back");

            int choice = io.readIntInRange("Select an option: ", 0, 6);
            try {
                switch (choice) {
                    case 1 -> io.printMovieTable(movieService.listAllMovies());
                    case 2 -> addMovieFlow();
                    case 3 -> updateMovieFlow();
                    case 4 -> addLanguageFlow();
                    case 5 -> addCastFlow();
                    case 6 -> {
                        io.printMovieTable(movieService.listAllMovies());
                        String target = io.readNonBlank("Enter Movie ID or Title to delete: ");
                        if (io.readYesNo("Confirm deletion of '" + target + "'? (y/n): ")) {
                            movieService.deleteMovie(target);
                            io.printSuccess("Movie deleted.");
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

    private void addMovieFlow() {
        String title = io.readNonBlank("Title: ");
        LocalDate releaseDate = io.readDate("Release Date (yyyy-MM-dd): ");
        double duration = io.readDouble("Duration (minutes): ", 1, 1000);
        double imdb = io.readDouble("IMDb Score (0-10): ", 0, 10);
        String genre = io.readNonBlank("Genre: ");
        double budget = io.readDouble("Budget ($): ", 1, 10_000_000_000.0);
        double revenue = io.readDouble("Revenue ($): ", 0, 50_000_000_000.0);
        String poster = io.readOptional("Poster URL (optional): ");
        String country = io.readNonBlank("Country: ");

        io.println("--- Director Info ---");
        String dirFirst = io.readNonBlank("Director First Name: ");
        String dirLast = io.readNonBlank("Director Last Name: ");
        String dirNat = io.readNonBlank("Director Nationality: ");
        LocalDate dirDob = io.readOptionalDate("Director Date of Birth (yyyy-MM-dd, optional): ");
        String dirGender = io.readOptional("Director Gender (optional): ");
        String dirSocial = io.readOptional("Director Social URL (optional): ");
        Director director = new Director(dirFirst, dirLast, dirNat, dirDob, dirGender, dirSocial);

        String langName = io.readNonBlank("Primary Language: ");
        String langRegion = io.readOptional("Language Region (optional): ");
        Language primaryLang = new Language(langName, true, langRegion);

        Movie created = movieService.addMovie(new MovieService.CreateMovieRequest(
                title, releaseDate, duration, imdb, genre, director,
                List.of(primaryLang), List.of(), budget, revenue, poster, country
        ));
        io.printSuccess("Movie '" + created.getTitle() + "' added with ID: " + created.getId());
    }

    private void updateMovieFlow() {
        io.printMovieTable(movieService.listAllMovies());
        String query = io.readNonBlank("Enter Movie ID or Title to update: ");
        Movie movie = movieService.findByIdOrTitle(query).orElse(null);
        if (movie == null) {
            io.printWarning("Movie not found: " + query);
            return;
        }
        io.println("Leave any field blank to keep the existing value.");
        String title = io.readOptional("Title [" + movie.getTitle() + "]: ");
        LocalDate releaseDate = io.readOptionalDate("Release Date [" + movie.getReleaseDate() + "] (yyyy-MM-dd): ");
        Double duration = io.readOptionalDouble("Duration [" + movie.getDurationMinutes() + "]: ", 1, 1000);
        Double imdb = io.readOptionalDouble("IMDb Score [" + movie.getImdbScore() + "]: ", 0, 10);
        Double rate = io.readOptionalDouble("User Rating [" + movie.getUserRating() + "] (0-5): ", 0, 5);
        String genre = io.readOptional("Genre [" + movie.getGenre() + "]: ");
        Double budget = io.readOptionalDouble("Budget [" + movie.getBudget() + "]: ", 1, 10_000_000_000.0);
        Double revenue = io.readOptionalDouble("Revenue [" + movie.getRevenue() + "]: ", 0, 50_000_000_000.0);
        String poster = io.readOptional("Poster URL [" + movie.getPosterUrl() + "]: ");
        String country = io.readOptional("Country [" + movie.getCountry() + "]: ");

        Movie updated = movieService.updateMovie(movie.getId(), new MovieService.UpdateMovieRequest(
                title, releaseDate, duration, imdb, rate, genre, budget, revenue, poster, country
        ));
        io.printSuccess("Updated movie '" + updated.getTitle() + "' (" + updated.getId() + ").");
    }

    private void addLanguageFlow() {
        io.printMovieTable(movieService.listAllMovies());
        String movieId = io.readNonBlank("Movie ID: ");
        String langName = io.readNonBlank("Language Name: ");
        boolean original = io.readYesNo("Is original language? (y/n): ");
        String region = io.readOptional("Region (optional): ");
        movieService.addLanguage(movieId, new Language(langName, original, region));
        io.printSuccess("Language added.");
    }

    private void addCastFlow() {
        io.printMovieTable(movieService.listAllMovies());
        String movieId = io.readNonBlank("Movie ID: ");
        String first = io.readNonBlank("Actor First Name: ");
        String last = io.readNonBlank("Actor Last Name: ");
        LocalDate dob = io.readOptionalDate("Date of Birth (yyyy-MM-dd, optional): ");
        String gender = io.readOptional("Gender (optional): ");
        String nationality = io.readNonBlank("Nationality: ");
        CastMember member = new CastMember(first, last, dob, gender, nationality);
        String award = io.readOptional("Notable Award (optional): ");
        if (award != null) {
            member.addAward(award);
        }
        movieService.addCastMember(movieId, member);
        io.printSuccess("Cast member '" + member.getFullName() + "' added.");
    }

    private void manageSeriesMenu() {
        while (true) {
            io.printHeader("Manage Series");
            io.println("1. List All Series");
            io.println("2. Create Series");
            io.println("3. Add Movie to Series");
            io.println("4. Remove Movie from Series");
            io.println("5. Delete Series");
            io.println("0. Back");

            int choice = io.readIntInRange("Select an option: ", 0, 5);
            try {
                switch (choice) {
                    case 1 -> {
                        List<Series> all = seriesService.listAllSeries();
                        if (all.isEmpty()) {
                            io.println("No series configured.");
                        } else {
                            for (Series s : all) {
                                io.printf("- %s | %s (%s) | %d movie(s)%n",
                                        s.getId(), s.getName(), s.getReleaseDate(), s.getMovieCount());
                            }
                        }
                    }
                    case 2 -> {
                        String name = io.readNonBlank("Series Name: ");
                        String desc = io.readOptional("Description: ");
                        LocalDate date = io.readDate("Release Date (yyyy-MM-dd): ");
                        Series created = seriesService.createSeries(name, desc, date);
                        io.printSuccess("Series created with ID: " + created.getId());
                    }
                    case 3 -> {
                        String seriesId = io.readNonBlank("Series ID: ");
                        io.printMovieTable(movieService.listAllMovies());
                        String movieId = io.readNonBlank("Movie ID to add: ");
                        seriesService.addMovieToSeries(seriesId, movieId);
                        io.printSuccess("Movie added to series.");
                    }
                    case 4 -> {
                        String seriesId = io.readNonBlank("Series ID: ");
                        String movieId = io.readNonBlank("Movie ID to remove: ");
                        seriesService.removeMovieFromSeries(seriesId, movieId);
                        io.printSuccess("Movie removed from series.");
                    }
                    case 5 -> {
                        String seriesId = io.readNonBlank("Series ID to delete: ");
                        seriesService.deleteSeries(seriesId);
                        io.printSuccess("Series deleted.");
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

    private void managePlansMenu(Admin admin) {
        while (true) {
            io.printHeader("Manage Subscription Plans");
            io.printPlansTable(subscriptionService.getAllPlans());
            io.println("1. Update Plan Details");
            io.println("0. Back");

            int choice = io.readIntInRange("Select an option: ", 0, 1);
            if (choice == 0) {
                return;
            }
            try {
                String rawTier = io.readNonBlank("Enter Plan to modify (BASIC, STANDARD, PREMIUM): ");
                PlanTier tier = PlanTier.fromString(rawTier).orElse(null);
                if (tier == null) {
                    io.printError("Unknown plan tier.");
                    continue;
                }
                Plan existing = subscriptionService.getPlan(tier);
                io.println("Leave any field blank to keep the existing value.");
                Integer maxMovies = io.readOptionalInt("Max Movies/Month [" + existing.getMaxMoviesPerMonth() + "]: ", 0, 1000);
                Double price = io.readOptionalDouble("Monthly Price [" + existing.getMonthlyPrice() + "]: ", 0, 10000);
                String resolution = io.readOptional("Resolution [" + existing.getResolution() + "]: ");
                Integer devices = io.readOptionalInt("Device Access [" + existing.getDeviceAccess() + "]: ", 0, 100);
                Integer family = io.readOptionalInt("Family Sharing [" + existing.getFamilySharing() + "]: ", 0, 50);
                String benefit = io.readOptional("Additional Benefit [" + existing.getAdditionalBenefit() + "]: ");

                subscriptionService.updatePlan(admin, tier, new SubscriptionService.PlanUpdateRequest(
                        maxMovies, price, resolution, devices, family, benefit
                ));
                io.printSuccess("Plan '" + tier.getDisplayName() + "' updated and saved.");
            } catch (WatchItException ex) {
                io.printError(ex.getMessage());
            }
        }
    }

    private void analyticsMenu() {
        while (true) {
            io.printHeader("Analytics & Reports");
            io.println("1. Platform Summary Dashboard");
            io.println("2. All Users Engagement Report");
            io.println("3. Single User Detailed Stats");
            io.println("0. Back");

            int choice = io.readIntInRange("Select an option: ", 0, 3);
            try {
                switch (choice) {
                    case 1 -> showPlatformSummary();
                    case 2 -> showAllUserStats();
                    case 3 -> {
                        String query = io.readNonBlank("Enter User ID or Username: ");
                        User user = authService.findUserByIdOrUsername(query).orElse(null);
                        if (user == null) {
                            io.printWarning("User not found.");
                        } else {
                            printUserStatsDetail(analyticsService.getUserStats(user.getId()));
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

    private void showPlatformSummary() {
        AdminAnalyticsService.PlatformStats stats = analyticsService.getPlatformStats();
        io.printDivider();
        io.printf("%-24s: %d users, %d admins%n", "Accounts", stats.totalUsers(), stats.totalAdmins());
        io.printf("%-24s: %d movies, %d series%n", "Catalog", stats.totalMovies(), stats.totalSeries());
        io.printf("%-24s: %d views (%d watch records)%n", "Engagement", stats.totalMovieViews(), stats.totalWatchRecords());
        io.printf("%-24s: $%,.2f%n", "Completed Revenue", stats.totalRevenue());
        io.println("Subscriptions by Tier:");
        stats.subscriptionsByTier().forEach((tier, count) ->
                io.printf("  - %-10s: %d%n", tier.getDisplayName(), count));
        if (stats.mostWatchedMovie() != null) {
            io.printf("%-24s: %s (%d views)%n", "Most Watched",
                    stats.mostWatchedMovie().getTitle(), stats.mostWatchedMovie().getViews());
        }
        if (stats.highestRatedMovie() != null) {
            io.printf("%-24s: %s (IMDb %.1f)%n", "Highest Rated",
                    stats.highestRatedMovie().getTitle(), stats.highestRatedMovie().getImdbScore());
        }
        io.printDivider();
    }

    private void showAllUserStats() {
        List<AdminAnalyticsService.UserStats> all = analyticsService.getAllUserStats();
        if (all.isEmpty()) {
            io.println("No users found.");
            return;
        }
        io.println("------------------------------------------------------------------------------------------------");
        io.printf("%-10s %-14s %-10s %-8s %-10s %-14s %-10s%n",
                "User ID", "Username", "Plan", "Watches", "Avg Rate", "Fav Genre", "Spend");
        io.println("------------------------------------------------------------------------------------------------");
        for (AdminAnalyticsService.UserStats s : all) {
            io.printf("%-10s %-14s %-10s %-8d %-10s %-14s $%-9.2f%n",
                    s.user().getId(),
                    s.user().getUsername(),
                    s.currentTier().getDisplayName(),
                    s.totalWatches(),
                    s.averageRatingGiven() != null ? String.format("%.2f", s.averageRatingGiven()) : "N/A",
                    s.favoriteGenre(),
                    s.totalSpend());
        }
        io.println("------------------------------------------------------------------------------------------------");
    }

    private void printUserStatsDetail(AdminAnalyticsService.UserStats s) {
        io.printDivider();
        io.printf("%-24s: %s (%s)%n", "User", s.user().getFullName(), s.user().getId());
        io.printf("%-24s: %s | %s%n", "Username / Email", s.user().getUsername(), s.user().getEmail());
        io.printf("%-24s: %s (%d/%d this cycle)%n", "Subscription Plan",
                s.currentTier().getDisplayName(), s.moviesWatchedThisCycle(), s.monthlyQuota());
        io.printf("%-24s: %d total (%d unique)%n", "Movies Watched", s.totalWatches(), s.uniqueMoviesWatched());
        io.printf("%-24s: %s%n", "Average Rating Given",
                s.averageRatingGiven() != null ? String.format("%.2f / 5", s.averageRatingGiven()) : "No ratings");
        io.printf("%-24s: %s%n", "Favorite Genre", s.favoriteGenre());
        io.printf("%-24s: %d movie(s)%n", "To-Watch List Size", s.toWatchCount());
        io.printf("%-24s: $%,.2f%n", "Total Spend", s.totalSpend());
        io.printDivider();
    }

    private void printUsersTable(List<User> users) {
        if (users.isEmpty()) {
            io.println("No users found.");
            return;
        }
        io.println("--------------------------------------------------------------------------------------------");
        io.printf("%-10s %-20s %-15s %-28s %-10s%n", "ID", "Full Name", "Username", "Email", "Plan");
        io.println("--------------------------------------------------------------------------------------------");
        for (User user : users) {
            io.printf("%-10s %-20s %-15s %-28s %-10s%n",
                    user.getId(),
                    user.getFullName(),
                    user.getUsername(),
                    user.getEmail(),
                    user.getSubscription().getPlanTier().getDisplayName());
        }
        io.println("--------------------------------------------------------------------------------------------");
        io.println("Total users: " + users.size());
    }
}
