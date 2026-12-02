package com.watchit.repository.json;

import com.watchit.domain.model.Series;
import com.watchit.repository.SeriesRepository;

import java.nio.file.Path;
import java.util.Optional;

public final class JsonSeriesRepository extends AbstractJsonRepository<Series, String> implements SeriesRepository {

    public JsonSeriesRepository(Path filePath) {
        super(filePath, Series.class, Series::getId);
    }

    @Override
    public synchronized Optional<Series> findByNameIgnoreCase(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        String normalized = name.trim();
        return findAll().stream()
                .filter(s -> s.getName().equalsIgnoreCase(normalized))
                .findFirst();
    }
}
