package com.watchit.service;

import com.watchit.config.AppConfig;
import com.watchit.config.ApplicationContext;
import com.watchit.domain.model.Movie;
import com.watchit.domain.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DiscoveryServiceTest {

    @TempDir
    Path tempDir;

    private ApplicationContext ctx;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
        ctx = new ApplicationContext(new AppConfig(tempDir), clock);
        ctx.initialize();
    }

    @Test
    void searchSupportsTitleGenreDirectorActorAndLanguageAccurately() {
        DiscoveryService discovery = ctx.getDiscoveryService();

        assertEquals(1, discovery.searchByTitle("inception").size());
        assertTrue(discovery.searchByGenre("sci-fi").size() >= 3);
        assertEquals(3, discovery.searchByDirector("nolan").size());
        assertEquals(1, discovery.searchByActor("dicaprio").size());
        assertEquals(1, discovery.searchByLanguage("korean").size());
        assertEquals("Parasite", discovery.searchByLanguage("korean").get(0).getTitle());
    }

    @Test
    void sortingWorksAscendingAndDescendingWithoutMutatingRepositoryOrder() {
        DiscoveryService discovery = ctx.getDiscoveryService();

        List<Movie> descViews = discovery.sortMovies(DiscoveryService.MovieSortBy.VIEWS, DiscoveryService.SortDirection.DESC);
        List<Movie> ascViews = discovery.sortMovies(DiscoveryService.MovieSortBy.VIEWS, DiscoveryService.SortDirection.ASC);

        assertTrue(descViews.get(0).getViews() >= descViews.get(descViews.size() - 1).getViews());
        assertTrue(ascViews.get(0).getViews() <= ascViews.get(ascViews.size() - 1).getViews());
        assertEquals(descViews.get(0).getId(), ascViews.get(ascViews.size() - 1).getId());
    }

    @Test
    void recommendationsExcludeAlreadyWatchedMoviesAndMatchPreferences() {
        DiscoveryService discovery = ctx.getDiscoveryService();
        User alex = ctx.getAuthService().findUserByIdOrUsername("alex").orElseThrow();

        // Initially no watch history -> popular fallback
        DiscoveryService.RecommendationResult initial = discovery.recommendForUser(alex.getId(), 5);
        assertTrue(initial.fallbackPopular());
        assertEquals(5, initial.movies().size());

        // Watch Inception (Sci-Fi, Nolan) with rating 5
        ctx.getWatchService().watchMovie(alex.getId(), "Inception", 5);

        DiscoveryService.RecommendationResult personalized = discovery.recommendForUser(alex.getId(), 5);
        assertFalse(personalized.fallbackPopular());
        assertTrue(personalized.movies().stream().noneMatch(m -> m.getTitle().equals("Inception")),
                "Recommendations must exclude already-watched movies");
        assertEquals("Interstellar", personalized.movies().get(0).getTitle(),
                "Same director + same genre (Nolan Sci-Fi) should rank highest");
    }
}
