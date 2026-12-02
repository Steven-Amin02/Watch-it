package com.watchit.repository.json;

import com.watchit.domain.model.Movie;
import com.watchit.repository.MovieRepository;

import java.nio.file.Path;
import java.util.Optional;

public final class JsonMovieRepository extends AbstractJsonRepository<Movie, String> implements MovieRepository {

    public JsonMovieRepository(Path filePath) {
        super(filePath, Movie.class, Movie::getId);
    }

    @Override
    public synchronized Optional<Movie> findByTitleIgnoreCase(String title) {
        if (title == null || title.isBlank()) {
            return Optional.empty();
        }
        String normalized = title.trim();
        return findAll().stream()
                .filter(m -> m.getTitle().equalsIgnoreCase(normalized))
                .findFirst();
    }
}
