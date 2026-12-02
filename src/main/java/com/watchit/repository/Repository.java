package com.watchit.repository;

import java.util.List;
import java.util.Optional;

/**
 * Generic persistence contract decoupling business services from storage technology.
 */
public interface Repository<T, ID> {
    Optional<T> findById(ID id);

    List<T> findAll();

    T save(T entity);

    boolean deleteById(ID id);

    boolean existsById(ID id);

    long count();
}
