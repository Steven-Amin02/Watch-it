package com.watchit.domain.model;

import com.watchit.domain.validation.Validators;

import java.time.LocalDate;

/**
 * Immutable record of a user watching a movie with an optional 1-5 rating.
 */
public record WatchRecord(
        String id,
        String userId,
        String movieId,
        String movieTitle,
        LocalDate watchedAt,
        Integer rating
) {
    public WatchRecord {
        id = Validators.requireNonBlank(id, "Watch record ID");
        userId = Validators.requireNonBlank(userId, "User ID");
        movieId = Validators.requireNonBlank(movieId, "Movie ID");
        movieTitle = Validators.requireNonBlank(movieTitle, "Movie title");
        if (watchedAt == null) {
            throw new IllegalArgumentException("Watch date cannot be null.");
        }
        Validators.validateRating(rating);
    }
}
