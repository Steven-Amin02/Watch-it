package com.watchit.repository.json;

import com.watchit.domain.model.WatchRecord;
import com.watchit.repository.WatchRecordRepository;

import java.nio.file.Path;
import java.util.List;

public final class JsonWatchRecordRepository extends AbstractJsonRepository<WatchRecord, String> implements WatchRecordRepository {

    public JsonWatchRecordRepository(Path filePath) {
        super(filePath, WatchRecord.class, WatchRecord::id);
    }

    @Override
    public synchronized List<WatchRecord> findByUserId(String userId) {
        if (userId == null || userId.isBlank()) {
            return List.of();
        }
        return findAll().stream()
                .filter(r -> r.userId().equals(userId))
                .toList();
    }

    @Override
    public synchronized List<WatchRecord> findByMovieId(String movieId) {
        if (movieId == null || movieId.isBlank()) {
            return List.of();
        }
        return findAll().stream()
                .filter(r -> r.movieId().equals(movieId))
                .toList();
    }
}
