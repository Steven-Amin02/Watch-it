package com.watchit.repository;

import com.watchit.domain.model.WatchRecord;

import java.util.List;

public interface WatchRecordRepository extends Repository<WatchRecord, String> {
    List<WatchRecord> findByUserId(String userId);

    List<WatchRecord> findByMovieId(String movieId);
}
