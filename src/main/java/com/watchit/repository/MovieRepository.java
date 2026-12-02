package com.watchit.repository;

import com.watchit.domain.model.Movie;

import java.util.Optional;

public interface MovieRepository extends Repository<Movie, String> {
    Optional<Movie> findByTitleIgnoreCase(String title);
}
