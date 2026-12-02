package com.watchit.service;

import com.watchit.domain.model.Director;
import com.watchit.domain.model.Language;
import com.watchit.domain.model.Movie;
import com.watchit.domain.model.Series;
import com.watchit.exception.DuplicateResourceException;
import com.watchit.repository.json.JsonMovieRepository;
import com.watchit.repository.json.JsonSeriesRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MovieAndSeriesServiceTest {

    @TempDir
    Path tempDir;

    private Clock fixedClock;
    private MovieService movieService;
    private SeriesService seriesService;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC);
        JsonMovieRepository movieRepo = new JsonMovieRepository(tempDir.resolve("movies.json"));
        JsonSeriesRepository seriesRepo = new JsonSeriesRepository(tempDir.resolve("series.json"));
        IdGenerator idGen = new IdGenerator();
        movieService = new MovieService(movieRepo, idGen, fixedClock);
        seriesService = new SeriesService(seriesRepo, movieRepo, idGen, fixedClock);
    }

    @Test
    void crudAndRecentReleaseFilterWorkDeterministically() {
        Director dir = new Director("Christopher", "Nolan", "British", LocalDate.of(1970, 7, 30), "Male", "");
        Movie oldMovie = movieService.addMovie(new MovieService.CreateMovieRequest(
                "Old Classic", LocalDate.of(2020, 1, 10), 120, 8.2, "Drama",
                dir, List.of(new Language("English", true, "US")), List.of(), 10_000_000, 50_000_000, "", "USA"));

        Movie recentMovie = movieService.addMovie(new MovieService.CreateMovieRequest(
                "Fresh Drop", LocalDate.of(2026, 6, 10), 110, 8.6, "Sci-Fi",
                dir, List.of(new Language("English", true, "US")), List.of(), 30_000_000, 90_000_000, "", "UK"));

        assertThrows(DuplicateResourceException.class, () -> movieService.addMovie(new MovieService.CreateMovieRequest(
                "fresh drop", LocalDate.of(2026, 6, 10), 110, 8.6, "Sci-Fi",
                dir, List.of(), List.of(), 30_000_000, 90_000_000, "", "UK")));

        List<Movie> last10Days = movieService.getRecentlyReleasedMovies(10);
        assertEquals(1, last10Days.size());
        assertEquals(recentMovie.getId(), last10Days.get(0).getId());

        Movie updated = movieService.updateMovie(oldMovie.getId(), new MovieService.UpdateMovieRequest(
                "Remastered Classic", null, 125.0, 8.5, 4.7, null, null, null, null, null));
        assertEquals("Remastered Classic", updated.getTitle());
        assertEquals(4.7, updated.getUserRating());

        Series trilogy = seriesService.createSeries("Director Showcase", "Selected works", LocalDate.of(2020, 1, 10));
        seriesService.addMovieToSeries(trilogy.getId(), oldMovie.getId());
        seriesService.addMovieToSeries(trilogy.getId(), recentMovie.getId());

        SeriesService.SeriesDetails details = seriesService.getSeriesDetails(trilogy.getId());
        assertEquals(2, details.movies().size());

        movieService.deleteMovie(oldMovie.getId());
        assertEquals(1, movieService.listAllMovies().size());
    }
}
