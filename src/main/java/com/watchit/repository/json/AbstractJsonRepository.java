package com.watchit.repository.json;

import com.watchit.repository.Repository;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Base JSON-backed repository maintaining an in-memory index synchronized with atomic disk writes.
 */
public abstract class AbstractJsonRepository<T, ID> implements Repository<T, ID> {
    private final JsonFileStore<T> store;
    private final Function<T, ID> idExtractor;
    private final Map<ID, T> cache = new LinkedHashMap<>();

    protected AbstractJsonRepository(Path filePath, Class<T> entityClass, Function<T, ID> idExtractor) {
        this.store = new JsonFileStore<>(filePath, entityClass);
        this.idExtractor = Objects.requireNonNull(idExtractor, "idExtractor must not be null");
        loadFromDisk();
    }

    private void loadFromDisk() {
        List<T> loaded = store.readAll();
        cache.clear();
        for (T item : loaded) {
            ID id = idExtractor.apply(item);
            if (id != null) {
                cache.put(id, item);
            }
        }
    }

    private void persist() {
        store.writeAll(new ArrayList<>(cache.values()));
    }

    @Override
    public synchronized Optional<T> findById(ID id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(cache.get(id));
    }

    @Override
    public synchronized List<T> findAll() {
        return new ArrayList<>(cache.values());
    }

    @Override
    public synchronized T save(T entity) {
        Objects.requireNonNull(entity, "Entity must not be null");
        ID id = Objects.requireNonNull(idExtractor.apply(entity), "Entity ID must not be null");
        cache.put(id, entity);
        persist();
        return entity;
    }

    @Override
    public synchronized boolean deleteById(ID id) {
        if (id == null || !cache.containsKey(id)) {
            return false;
        }
        cache.remove(id);
        persist();
        return true;
    }

    @Override
    public synchronized boolean existsById(ID id) {
        return id != null && cache.containsKey(id);
    }

    @Override
    public synchronized long count() {
        return cache.size();
    }
}
