package com.watchit.cli;

import com.watchit.config.AppConfig;
import com.watchit.config.ApplicationContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class WatchItCliEndToEndTest {

    @TempDir
    Path tempDir;

    private String runScript(ApplicationContext ctx, String... lines) {
        String scriptedInput = String.join(System.lineSeparator(), lines) + System.lineSeparator();
        ByteArrayOutputStream outputBuffer = new ByteArrayOutputStream();
        ConsoleIO io = new ConsoleIO(
                new ByteArrayInputStream(scriptedInput.getBytes(StandardCharsets.UTF_8)),
                new PrintStream(outputBuffer, true, StandardCharsets.UTF_8)
        );

        SubscriptionMenuController subMenu = new SubscriptionMenuController(
                io, ctx.getSubscriptionService(), ctx.getPaymentService(), ctx.getClock());
        MovieExplorerController explorer = new MovieExplorerController(
                io, ctx.getAuthService(), ctx.getMovieService(), ctx.getWatchService(),
                ctx.getSubscriptionService(), subMenu);
        UserMenuController userMenu = new UserMenuController(
                io, ctx.getAuthService(), ctx.getMovieService(), ctx.getSeriesService(),
                ctx.getDiscoveryService(), ctx.getWatchService(), explorer, subMenu);
        AdminMenuController adminMenu = new AdminMenuController(
                io, ctx.getAuthService(), ctx.getMovieService(), ctx.getSeriesService(),
                ctx.getSubscriptionService(), ctx.getAnalyticsService());

        new WatchItCli(io, ctx.getAuthService(), userMenu, adminMenu, subMenu).run();
        return outputBuffer.toString(StandardCharsets.UTF_8);
    }

    @Test
    void userDiscoversWatchesByRowNumberAndAdminInspectsAnalytics() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
        ApplicationContext ctx = new ApplicationContext(new AppConfig(tempDir), clock);
        ctx.initialize();

        String transcript = runScript(ctx,
                "1",             // Log In
                "alex",          // Username
                "Watch@1234",    // Password
                "2",             // Search Catalog
                "1",             // Smart Search (All Fields)
                "nolan",         // Query
                "1",             // Pick row #1 (Inception) -> Movie Detail Card
                "2",             // + Add to Watchlist
                "1",             // ▶ Play Movie
                "5",             // Rate 5 stars
                "0",             // Back from Movie Detail
                "0",             // Back from Search results
                "0",             // Back from Search menu
                "3",             // My Library
                "2",             // Watch History
                "0",             // Back from History
                "0",             // Back from Library
                "0",             // Log Out User
                "1",             // Log In
                "admin",         // Admin Username
                "Admin@1234",    // Admin Password
                "1",             // Dashboard & Analytics
                "1",             // User Engagement Report
                "1",             // Drill into user #1 (alex)
                "0",             // Back from User Engagement
                "0",             // Back from Analytics
                "0",             // Log Out Admin
                "0"              // Exit App
        );

        assertTrue(transcript.contains("Saved 'Inception' to your Watchlist."));
        assertTrue(transcript.contains("Now Playing: Inception"));
        assertTrue(transcript.contains("Finished 'Inception'"));
        assertTrue(transcript.contains("Subscriptions by Tier:"));
        assertTrue(transcript.contains("Goodbye!"));
        assertFalse(transcript.contains("[X] "), "Clean session should produce no errors:\n" + transcript);
    }

    @Test
    void newUserSignUpWizardAndInlineSubscriptionRecoveryCheckoutWorkSeamlessly() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
        ApplicationContext ctx = new ApplicationContext(new AppConfig(tempDir), clock);
        ctx.initialize();

        String transcript = runScript(ctx,
                "2",                      // Create Account
                "Nadia",                  // First name
                "Hassan",                 // Last name
                "nadia.h",                // Username
                "wrong@gmail.com",        // Bad email -> retried inline without losing fields!
                "nadia@watchit.com",      // Valid user email
                "Strong@2026",            // Valid password
                "y",                      // Sign in right now
                "n",                      // Skip onboarding plan to test inline recovery on Play
                "1",                      // Discover & Browse
                "2",                      // Browse All Movies
                "1",                      // Pick movie #1 (Inception)
                "1",                      // ▶ Play Movie -> triggers inline subscription recovery!
                "y",                      // Subscribe now? Yes
                "1",                      // Choose [1] Basic plan
                "y",                      // Enable auto-renew
                "4532015112830366",       // Valid Visa
                "Nadia Hassan",           // Cardholder
                "123",                    // CVV
                "12/28",                  // Expiry
                "4",                      // Immediately streams Inception -> rate 4 stars!
                "0",                      // Back from Movie Detail
                "0",                      // Back from All Movies
                "0",                      // Back from Discover
                "0",                      // Log Out
                "0"                       // Exit
        );

        assertTrue(transcript.contains("Email must end with '@watchit.com' or '@watchit.admin.com'."));
        assertTrue(transcript.contains("Welcome aboard, Nadia Hassan!"));
        assertTrue(transcript.contains("Payment Approved & Plan Activated!"));
        assertTrue(transcript.contains("****-****-****-0366"));
        assertTrue(transcript.contains("Now Playing: Inception"));
        assertTrue(transcript.contains("Finished 'Inception'"));
    }
}
