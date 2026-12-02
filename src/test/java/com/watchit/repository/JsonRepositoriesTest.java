package com.watchit.repository;

import com.watchit.domain.model.CastMember;
import com.watchit.domain.model.Director;
import com.watchit.domain.model.Language;
import com.watchit.domain.model.Movie;
import com.watchit.domain.model.Plan;
import com.watchit.domain.model.PlanTier;
import com.watchit.domain.model.Series;
import com.watchit.domain.model.Subscription;
import com.watchit.domain.model.User;
import com.watchit.domain.model.WatchRecord;
import com.watchit.repository.json.JsonMovieRepository;
import com.watchit.repository.json.JsonPlanRepository;
import com.watchit.repository.json.JsonSeriesRepository;
import com.watchit.repository.json.JsonUserRepository;
import com.watchit.repository.json.JsonWatchRecordRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class JsonRepositoriesTest {

    @TempDir
    Path tempDir;

    @Test
    void repositoriesPersistAndReloadFullObjectGraphsAcrossInstances() {
        Path usersFile = tempDir.resolve("users.json");
        Path moviesFile = tempDir.resolve("movies.json");
        Path seriesFile = tempDir.resolve("series.json");
        Path plansFile = tempDir.resolve("plans.json");
        Path watchFile = tempDir.resolve("watch-records.json");

        JsonUserRepository userRepo1 = new JsonUserRepository(usersFile);
        User user = new User("U-1", "alice", "hashed-pw", "alice@watchit.com", "Alice", "Smith");
        user.setSubscription(Subscription.active(PlanTier.PREMIUM, LocalDate.of(2026, 3, 1), true));
        user.getSubscription().incrementMoviesWatched();
        user.addToWatchMovie("M-1");
        userRepo1.save(user);

        JsonMovieRepository movieRepo1 = new JsonMovieRepository(moviesFile);
        Director dir = new Director("Denis", "Villeneuve", "Canadian", LocalDate.of(1967, 10, 3), "Male", "https://example.com");
        Movie movie = new Movie("M-1", "Arrival", LocalDate.of(2016, 11, 11), 116, 7.9, "Sci-Fi", dir, 47_000_000, 203_000_000, "https://img/a.jpg", "USA");
        movie.addLanguage(new Language("English", true, "US"));
        movie.addCastMember(new CastMember("Amy", "Adams", LocalDate.of(1974, 8, 20), "Female", "American"));
        movieRepo1.save(movie);

        JsonSeriesRepository seriesRepo1 = new JsonSeriesRepository(seriesFile);
        Series series = new Series("S-1", "Sci-Fi Greats", "Curated sci-fi", LocalDate.of(2020, 1, 1));
        series.addMovieId("M-1");
        seriesRepo1.save(series);

        JsonPlanRepository planRepo1 = new JsonPlanRepository(plansFile);
        planRepo1.save(new Plan(PlanTier.PREMIUM, 50, 35.0, "4K", 10, 4, "Priority"));

        JsonWatchRecordRepository watchRepo1 = new JsonWatchRecordRepository(watchFile);
        watchRepo1.save(new WatchRecord("W-1", "U-1", "M-1", "Arrival", LocalDate.of(2026, 3, 5), null));

        // Reload fresh repository instances from disk
        JsonUserRepository userRepo2 = new JsonUserRepository(usersFile);
        User reloadedUser = userRepo2.findByUsername("alice").orElseThrow();
        assertEquals(PlanTier.PREMIUM, reloadedUser.getSubscription().getPlanTier());
        assertEquals(1, reloadedUser.getSubscription().getMoviesWatchedThisCycle());
        assertEquals(1, reloadedUser.getToWatchMovieIds().size());

        JsonMovieRepository movieRepo2 = new JsonMovieRepository(moviesFile);
        Movie reloadedMovie = movieRepo2.findById("M-1").orElseThrow();
        assertEquals("Denis Villeneuve", reloadedMovie.getDirector().getFullName());
        assertEquals(1, reloadedMovie.getLanguages().size());
        assertEquals("Amy Adams", reloadedMovie.getCast().get(0).getFullName());

        JsonSeriesRepository seriesRepo2 = new JsonSeriesRepository(seriesFile);
        assertEquals(1, seriesRepo2.findById("S-1").orElseThrow().getMovieCount());

        JsonPlanRepository planRepo2 = new JsonPlanRepository(plansFile);
        assertEquals(35.0, planRepo2.findById(PlanTier.PREMIUM).orElseThrow().getMonthlyPrice());

        JsonWatchRecordRepository watchRepo2 = new JsonWatchRecordRepository(watchFile);
        WatchRecord reloadedRecord = watchRepo2.findByUserId("U-1").get(0);
        assertNull(reloadedRecord.rating(), "Optional null rating must round-trip cleanly without crashing");
    }
}
