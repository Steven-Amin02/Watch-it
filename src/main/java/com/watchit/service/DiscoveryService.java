package com.watchit.service;

import com.watchit.domain.model.CastMember;
import com.watchit.domain.model.Movie;
import com.watchit.domain.model.WatchRecord;
import com.watchit.domain.validation.Validators;
import com.watchit.repository.MovieRepository;
import com.watchit.repository.WatchRecordRepository;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Search, sort, and personalized recommendation engine.
 * Replaces the legacy Recommendation class that erroneously extended Movie.
 */
public final class DiscoveryService {
    private final MovieRepository movieRepository;
    private final WatchRecordRepository watchRecordRepository;

    public DiscoveryService(MovieRepository movieRepository, WatchRecordRepository watchRecordRepository) {
        this.movieRepository = Objects.requireNonNull(movieRepository);
        this.watchRecordRepository = Objects.requireNonNull(watchRecordRepository);
    }

    public enum MovieSortBy {
        USER_RATING,
        IMDB_SCORE,
        VIEWS,
        RELEASE_DATE,
        TITLE
    }

    public enum SortDirection {
        ASC,
        DESC
    }

    public record RecommendationResult(List<Movie> movies, boolean fallbackPopular) {
    }

    public List<Movie> searchByTitle(String query) {
        String term = normalizeQuery(query);
        return movieRepository.findAll().stream()
                .filter(m -> m.getTitle().toLowerCase(Locale.ROOT).contains(term))
                .toList();
    }

    public List<Movie> searchByGenre(String query) {
        String term = normalizeQuery(query);
        return movieRepository.findAll().stream()
                .filter(m -> m.getGenre().toLowerCase(Locale.ROOT).contains(term))
                .toList();
    }

    public List<Movie> searchByDirector(String query) {
        String term = normalizeQuery(query);
        return movieRepository.findAll().stream()
                .filter(m -> m.getDirector() != null
                        && m.getDirector().getFullName().toLowerCase(Locale.ROOT).contains(term))
                .toList();
    }

    public List<Movie> searchByActor(String query) {
        String term = normalizeQuery(query);
        return movieRepository.findAll().stream()
                .filter(m -> m.getCast().stream()
                        .anyMatch(c -> c.getFullName().toLowerCase(Locale.ROOT).contains(term)))
                .toList();
    }

    public List<Movie> searchByLanguage(String query) {
        String term = normalizeQuery(query);
        return movieRepository.findAll().stream()
                .filter(m -> m.getLanguages().stream()
                        .anyMatch(l -> l.name().toLowerCase(Locale.ROOT).contains(term)))
                .toList();
    }

    public List<Movie> sortMovies(MovieSortBy sortBy, SortDirection direction) {
        Objects.requireNonNull(sortBy, "Sort field cannot be null");
        Objects.requireNonNull(direction, "Sort direction cannot be null");

        Comparator<Movie> comparator = switch (sortBy) {
            case USER_RATING -> Comparator.comparingDouble(Movie::getUserRating);
            case IMDB_SCORE -> Comparator.comparingDouble(Movie::getImdbScore);
            case VIEWS -> Comparator.comparingInt(Movie::getViews);
            case RELEASE_DATE -> Comparator.comparing(Movie::getReleaseDate, Comparator.nullsLast(Comparator.naturalOrder()));
            case TITLE -> Comparator.comparing(Movie::getTitle, String.CASE_INSENSITIVE_ORDER);
        };

        if (direction == SortDirection.DESC) {
            comparator = comparator.reversed();
        }
        return movieRepository.findAll().stream()
                .sorted(comparator.thenComparing(Movie::getTitle, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * Generates personalized recommendations excluding movies the user has already watched.
     * Scores candidate movies by matching preferred genres, directors, and cast members.
     */
    public RecommendationResult recommendForUser(String userId, int limit) {
        Validators.requireNonBlank(userId, "User ID");
        int maxResults = Math.max(1, limit);

        List<Movie> allMovies = movieRepository.findAll();
        List<WatchRecord> history = watchRecordRepository.findByUserId(userId);
        Set<String> watchedIds = history.stream()
                .map(WatchRecord::movieId)
                .collect(Collectors.toSet());

        List<Movie> unwatched = allMovies.stream()
                .filter(m -> !watchedIds.contains(m.getId()))
                .toList();

        if (history.isEmpty() || unwatched.isEmpty()) {
            List<Movie> fallback = (unwatched.isEmpty() ? allMovies : unwatched).stream()
                    .sorted(Comparator.comparingDouble(Movie::getImdbScore).reversed()
                            .thenComparingInt(Movie::getViews).reversed())
                    .limit(maxResults)
                    .toList();
            return new RecommendationResult(fallback, true);
        }

        // Gather positive preference signals (skip explicitly disliked ratings 1-2 if user has higher-rated watches)
        Set<String> likedMovieIds = history.stream()
                .filter(r -> r.rating() == null || r.rating() >= 3)
                .map(WatchRecord::movieId)
                .collect(Collectors.toSet());
        if (likedMovieIds.isEmpty()) {
            likedMovieIds = watchedIds;
        }

        Set<String> preferredGenres = new HashSet<>();
        Set<String> preferredDirectors = new HashSet<>();
        Set<String> preferredActors = new HashSet<>();

        for (Movie movie : allMovies) {
            if (likedMovieIds.contains(movie.getId())) {
                preferredGenres.add(movie.getGenre().toLowerCase(Locale.ROOT));
                if (movie.getDirector() != null && !movie.getDirector().getFullName().isBlank()) {
                    preferredDirectors.add(movie.getDirector().getFullName().toLowerCase(Locale.ROOT));
                }
                for (CastMember member : movie.getCast()) {
                    preferredActors.add(member.getFullName().toLowerCase(Locale.ROOT));
                }
            }
        }

        record ScoredMovie(Movie movie, double score) {
        }

        List<ScoredMovie> scored = unwatched.stream()
                .map(movie -> {
                    double score = 0.0;
                    if (preferredGenres.contains(movie.getGenre().toLowerCase(Locale.ROOT))) {
                        score += 3.0;
                    }
                    if (movie.getDirector() != null
                            && preferredDirectors.contains(movie.getDirector().getFullName().toLowerCase(Locale.ROOT))) {
                        score += 4.0;
                    }
                    long matchingActors = movie.getCast().stream()
                            .filter(c -> preferredActors.contains(c.getFullName().toLowerCase(Locale.ROOT)))
                            .count();
                    score += matchingActors * 2.0;
                    return new ScoredMovie(movie, score);
                })
                .filter(sm -> sm.score() > 0.0)
                .sorted(Comparator.comparingDouble(ScoredMovie::score).reversed()
                        .thenComparing(sm -> sm.movie().getImdbScore(), Comparator.reverseOrder()))
                .limit(maxResults)
                .toList();

        if (scored.isEmpty()) {
            List<Movie> fallback = unwatched.stream()
                    .sorted(Comparator.comparingDouble(Movie::getImdbScore).reversed())
                    .limit(maxResults)
                    .toList();
            return new RecommendationResult(fallback, true);
        }

        return new RecommendationResult(scored.stream().map(ScoredMovie::movie).toList(), false);
    }

    private String normalizeQuery(String query) {
        return Validators.requireNonBlank(query, "Search query").toLowerCase(Locale.ROOT);
    }
}
