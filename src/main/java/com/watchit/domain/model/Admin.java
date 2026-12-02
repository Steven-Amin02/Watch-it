package com.watchit.domain.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.watchit.domain.validation.Validators;

public final class Admin extends Account {

    public Admin() {
        super();
    }

    public Admin(String id, String username, String passwordHash, String email, String firstName, String lastName) {
        super(id, username, passwordHash, Validators.validateAdminEmail(email), firstName, lastName);
    }

    @Override
    @JsonIgnore
    public AccountRole getRole() {
        return AccountRole.ADMIN;
    }

    @Override
    protected String validateRoleEmail(String email) {
        return Validators.validateAdminEmail(email);
    }

    @Override
    public String toString() {
        return "Admin{id='" + getId() + "', username='" + getUsername() + "'}";
    }
}
