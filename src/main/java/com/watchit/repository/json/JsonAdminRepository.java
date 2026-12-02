package com.watchit.repository.json;

import com.watchit.domain.model.Admin;
import com.watchit.repository.AdminRepository;

import java.nio.file.Path;
import java.util.Optional;

public final class JsonAdminRepository extends AbstractJsonRepository<Admin, String> implements AdminRepository {

    public JsonAdminRepository(Path filePath) {
        super(filePath, Admin.class, Admin::getId);
    }

    @Override
    public synchronized Optional<Admin> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        String normalized = username.trim();
        return findAll().stream()
                .filter(a -> a.getUsername().equalsIgnoreCase(normalized))
                .findFirst();
    }

    @Override
    public synchronized Optional<Admin> findByEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        String normalized = email.trim();
        return findAll().stream()
                .filter(a -> a.getEmail().equalsIgnoreCase(normalized))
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
