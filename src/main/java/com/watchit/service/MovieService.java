package com.watchit.service;

import com.watchit.domain.model.CastMember;
import com.watchit.domain.model.Director;
import com.watchit.domain.model.Language;
import com.watchit.domain.model.Movie;
import com.watchit.domain.validation.Validators;
import com.watchit.exception.DuplicateResourceException;
import com.watchit.exception.ResourceNotFoundException;
import com.watchit.repository.MovieRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Manages the shared movie catalog for both Users and Admins.
 */
public final class MovieService {
    private final MovieRepository movieRepository;
    private final IdGenerator idGenerator;
    private final Clock clock;

    public MovieService(MovieRepository movieRepository, IdGenerator idGenerator, Clock clock) {
        this.movieRepository = Objects.requireNonNull(movieRepository);
        this.idGenerator = Objects.requireNonNull(idGenerator);
        this.clock = Objects.requireNonNull(clock);
    }

    public record CreateMovieRequest(
            String title,
            LocalDate releaseDate,
            double durationMinutes,
            double imdbScore,
            String genre,
            Director director,
            List<Language> languages,
            List<CastMember> cast,
            double budget,
            double revenue,
            String posterUrl,
            String country
    ) {
    }

    public record UpdateMovieRequest(
            String title,
            LocalDate releaseDate,
            Double durationMinutes,
            Double imdbScore,
            Double userRating,
            String genre,
            Double budget,
            Double revenue,
            String posterUrl,
            String country
    ) {
    }

    public Movie addMovie(CreateMovieRequest req) {
        Objects.requireNonNull(req, "CreateMovieRequest cannot be null");
        String title = Validators.requireNonBlank(req.title(), "Title");
        Validators.validateNotFutureDate(req.releaseDate(), LocalDate.now(clock), "Release date");

        if (movieRepository.findByTitleIgnoreCase(title).isPresent()) {
            throw new DuplicateResourceException("A movie with title '" + title + "' already exists.");
        }

        String id = idGenerator.nextId("M", movieRepository::existsById);
        Movie movie = new Movie(
                id,
                title,
                req.releaseDate(),
                req.durationMinutes(),
                req.imdbScore(),
                req.genre(),
                req.director(),
                req.budget(),
                req.revenue(),
                req.posterUrl(),
                req.country()
        );
        if (req.languages() != null) {
            req.languages().forEach(movie::addLanguage);
        }
        if (req.cast() != null) {
            req.cast().forEach(movie::addCastMember);
        }
        return movieRepository.save(movie);
    }

    public Movie updateMovie(String movieId, UpdateMovieRequest req) {
        Objects.requireNonNull(req, "UpdateMovieRequest cannot be null");
        Movie movie = getMovieById(movieId);

        if (req.title() != null && !req.title().isBlank()) {
            movieRepository.findByTitleIgnoreCase(req.title().trim())
                    .filter(existing -> !existing.getId().equals(movieId))
                    .ifPresent(existing -> {
                        throw new DuplicateResourceException("Another movie already has title '" + req.title().trim() + "'.");
                    });
            movie.setTitle(req.title());
        }
        if (req.releaseDate() != null) {
            Validators.validateNotFutureDate(req.releaseDate(), LocalDate.now(clock), "Release date");
            movie.setReleaseDate(req.releaseDate());
        }
        if (req.durationMinutes() != null) {
            movie.setDurationMinutes(req.durationMinutes());
        }
        if (req.imdbScore() != null) {
            movie.setImdbScore(req.imdbScore());
        }
        if (req.userRating() != null) {
            movie.setUserRating(req.userRating());
        }
        if (req.genre() != null && !req.genre().isBlank()) {
            movie.setGenre(req.genre());
        }
        if (req.budget() != null) {
            movie.setBudget(req.budget());
        }
        if (req.revenue() != null) {
            movie.setRevenue(req.revenue());
        }
        if (req.posterUrl() != null) {
            movie.setPosterUrl(req.posterUrl());
        }
        if (req.country() != null && !req.country().isBlank()) {
            movie.setCountry(req.country());
        }
        return movieRepository.save(movie);
    }

    public Movie addLanguage(String movieId, Language language) {
        Movie movie = getMovieById(movieId);
        movie.addLanguage(language);
        return movieRepository.save(movie);
    }

    public Movie addCastMember(String movieId, CastMember castMember) {
        Movie movie = getMovieById(movieId);
        movie.addCastMember(castMember);
        return movieRepository.save(movie);
    }

    public void deleteMovie(String movieIdOrTitle) {
        Movie movie = findByIdOrTitle(movieIdOrTitle)
                .orElseThrow(() -> new ResourceNotFoundException("Movie not found: " + movieIdOrTitle));
        movieRepository.deleteById(movie.getId());
    }

    public List<Movie> listAllMovies() {
        return movieRepository.findAll();
    }

    public Movie getMovieById(String movieId) {
        return movieRepository.findById(movieId)
                .orElseThrow(() -> new ResourceNotFoundException("Movie not found with ID: " + movieId));
    }

    public Optional<Movie> findByIdOrTitle(String query) {
        if (query == null || query.isBlank()) {
            return Optional.empty();
        }
        String trimmed = query.trim();
        return movieRepository.findById(trimmed)
                .or(() -> movieRepository.findByTitleIgnoreCase(trimmed));
    }

    public List<Movie> getRecentlyReleasedMovies(int days) {
        Validators.validatePositive(days, "Days window");
        LocalDate cutoff = LocalDate.now(clock).minusDays(days);
        return movieRepository.findAll().stream()
                .filter(m -> m.getReleaseDate() != null && !m.getReleaseDate().isBefore(cutoff))
                .toList();
    }
}
