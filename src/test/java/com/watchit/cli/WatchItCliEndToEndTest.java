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

    @Test
    void scriptedUserAndAdminSessionRunsEndToEndCleanly() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
        ApplicationContext ctx = new ApplicationContext(new AppConfig(tempDir), clock);
        ctx.initialize();

        String scriptedInput = String.join(System.lineSeparator(),
                "2",             // Log In
                "alex",          // Username
                "Watch@1234",    // Password
                "1",             // View Personalized Recommendations
                "6",             // Watch a Movie
                "Inception",     // Movie Title
                "5",             // Rating
                "7",             // View Watch History
                "0",             // Log Out User
                "2",             // Log In
                "admin",         // Admin Username
                "Admin@1234",    // Admin Password
                "5",             // Analytics & Reports
                "1",             // Platform Summary Dashboard
                "0",             // Back from Analytics
                "0",             // Log Out Admin
                "0"              // Exit App
        ) + System.lineSeparator();

        ByteArrayOutputStream outputBuffer = new ByteArrayOutputStream();
        ConsoleIO io = new ConsoleIO(
                new ByteArrayInputStream(scriptedInput.getBytes(StandardCharsets.UTF_8)),
                new PrintStream(outputBuffer, true, StandardCharsets.UTF_8)
        );

        SubscriptionMenuController subMenu = new SubscriptionMenuController(
                io, ctx.getSubscriptionService(), ctx.getPaymentService());
        UserMenuController userMenu = new UserMenuController(
                io, ctx.getAuthService(), ctx.getMovieService(), ctx.getSeriesService(),
                ctx.getDiscoveryService(), ctx.getWatchService(), subMenu);
        AdminMenuController adminMenu = new AdminMenuController(
                io, ctx.getAuthService(), ctx.getMovieService(), ctx.getSeriesService(),
                ctx.getSubscriptionService(), ctx.getAnalyticsService());

        new WatchItCli(io, ctx.getAuthService(), userMenu, adminMenu).run();

        String transcript = outputBuffer.toString(StandardCharsets.UTF_8);
        assertTrue(transcript.contains("Now playing 'Inception'!"));
        assertTrue(transcript.contains("5 / 5"));
        assertTrue(transcript.contains("Admin Console [admin"));
        assertTrue(transcript.contains("Completed Revenue"));
        assertTrue(transcript.contains("Goodbye!"));
        assertFalse(transcript.contains("[ERROR]"), "Clean session should produce no errors:\n" + transcript);
    }
}
