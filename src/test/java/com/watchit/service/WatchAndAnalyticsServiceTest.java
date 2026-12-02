package com.watchit.service;

import com.watchit.config.AppConfig;
import com.watchit.config.ApplicationContext;
import com.watchit.domain.model.PaymentCard;
import com.watchit.domain.model.PlanTier;
import com.watchit.domain.model.User;
import com.watchit.exception.SubscriptionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class WatchAndAnalyticsServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void watchingEnforcesPerUserQuotaUpdatesRatingsAndFeedsAdminAnalytics() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
        ApplicationContext ctx = new ApplicationContext(new AppConfig(tempDir), clock);
        ctx.initialize();

        User u1 = (User) ctx.getAuthService().signUp("Noah", "Park", "noah", "Pass@1234", "noah@watchit.com");
        User u2 = (User) ctx.getAuthService().signUp("Emma", "Stone", "emma", "Pass@1234", "emma@watchit.com");

        // Non-plan user cannot watch
        assertThrows(SubscriptionException.class, () -> ctx.getWatchService().watchMovie(u1.getId(), "Inception", 5));

        // Subscribe both to BASIC (5 movies/mo, $10)
        PaymentCard visa = new PaymentCard("4532015112830366", "Test User", "123", YearMonth.of(2028, 12));
        ctx.getSubscriptionService().subscribeOrChangePlan(u1.getId(), PlanTier.BASIC, visa, false);
        ctx.getSubscriptionService().subscribeOrChangePlan(u2.getId(), PlanTier.BASIC, visa, false);

        // Add to To-Watch list, then watch -> automatically removed from To-Watch
        ctx.getWatchService().addToWatchList(u1.getId(), "Inception");
        assertEquals(1, ctx.getWatchService().getToWatchList(u1.getId()).size());

        ctx.getWatchService().watchMovie(u1.getId(), "Inception", 5);
        assertTrue(ctx.getWatchService().getToWatchList(u1.getId()).isEmpty());

        // Watch 4 more movies to hit BASIC limit of 5
        ctx.getWatchService().watchMovie(u1.getId(), "Interstellar", 4);
        ctx.getWatchService().watchMovie(u1.getId(), "Dune: Part Two", 5);
        WatchService.WatchResult fourth = ctx.getWatchService().watchMovie(u1.getId(), "Parasite", 4);
        assertNotNull(fourth.reminderMessage(), "Should warn when 1 movie remains");

        ctx.getWatchService().watchMovie(u1.getId(), "The Dark Knight", 5);
        // 6th watch fails for u1
        assertThrows(SubscriptionException.class, () ->
                ctx.getWatchService().watchMovie(u1.getId(), "The Shawshank Redemption", 5));

        // u2 still has full quota of 5 (regression test against legacy static MoviesWatched bug!)
        WatchService.WatchResult u2Watch = ctx.getWatchService().watchMovie(u2.getId(), "Parasite", 5);
        assertEquals(1, u2Watch.moviesWatchedThisCycle());
        assertEquals(4, u2Watch.moviesRemaining());

        // Verify AdminAnalyticsService computes accurate stats
        AdminAnalyticsService.UserStats u1Stats = ctx.getAnalyticsService().getUserStats(u1.getId());
        assertEquals(5, u1Stats.totalWatches());
        assertEquals(5, u1Stats.uniqueMoviesWatched());
        assertEquals(4.6, u1Stats.averageRatingGiven(), 0.01);
        assertEquals("Sci-Fi", u1Stats.favoriteGenre());
        assertEquals(10.0, u1Stats.totalSpend(), 0.01);

        AdminAnalyticsService.PlatformStats platform = ctx.getAnalyticsService().getPlatformStats();
        assertEquals(3, platform.totalUsers()); // alex + noah + emma
        assertEquals(20.0, platform.totalRevenue(), 0.01);
        assertEquals(2L, platform.subscriptionsByTier().get(PlanTier.BASIC));
        assertEquals(1L, platform.subscriptionsByTier().get(PlanTier.STANDARD));
    }
}
