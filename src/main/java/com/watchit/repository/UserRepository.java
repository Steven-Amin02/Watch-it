package com.watchit.repository;

import com.watchit.domain.model.User;

import java.util.Optional;

public interface UserRepository extends Repository<User, String> {
    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);
}
