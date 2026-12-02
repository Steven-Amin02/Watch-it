package com.watchit.repository;

import com.watchit.domain.model.Admin;

import java.util.Optional;

public interface AdminRepository extends Repository<Admin, String> {
    Optional<Admin> findByUsername(String username);

    Optional<Admin> findByEmail(String email);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);
}
