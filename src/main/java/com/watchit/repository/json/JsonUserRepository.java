package com.watchit.repository.json;

import com.watchit.domain.model.User;
import com.watchit.repository.UserRepository;

import java.nio.file.Path;
import java.util.Optional;

public final class JsonUserRepository extends AbstractJsonRepository<User, String> implements UserRepository {

    public JsonUserRepository(Path filePath) {
        super(filePath, User.class, User::getId);
    }

    @Override
    public synchronized Optional<User> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        String normalized = username.trim();
        return findAll().stream()
                .filter(u -> u.getUsername().equalsIgnoreCase(normalized))
                .findFirst();
    }

    @Override
    public synchronized Optional<User> findByEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        String normalized = email.trim();
        return findAll().stream()
                .filter(u -> u.getEmail().equalsIgnoreCase(normalized))
                .findFirst();
    }

    @Override
    public boolean existsByUsername(String username) {
        return findByUsername(username).isPresent();
    }

    @Override
    public boolean existsByEmail(String email) {
        return findByEmail(email).isPresent();
    }
}
