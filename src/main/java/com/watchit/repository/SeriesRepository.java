package com.watchit.repository;

import com.watchit.domain.model.Series;

import java.util.Optional;

public interface SeriesRepository extends Repository<Series, String> {
    Optional<Series> findByNameIgnoreCase(String name);
}
