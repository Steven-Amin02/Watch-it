package com.watchit.domain.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.watchit.domain.validation.Validators;

import java.util.Objects;

/**
 * Base account model shared by Users and Admins. Stores hashed passwords rather than plaintext.
 */
public abstract class Account {
    private String id;
    private String username;
    private String passwordHash;
    private String email;
    private String firstName;
    private String lastName;

    protected Account() {
    }

    protected Account(String id, String username, String passwordHash, String email, String firstName, String lastName) {
        this.id = Validators.requireNonBlank(id, "Account ID");
        this.username = Validators.validateUsername(username);
        this.passwordHash = Validators.requireNonBlank(passwordHash, "Password hash");
        this.email = Validators.requireNonBlank(email, "Email").toLowerCase();
        this.firstName = Validators.validatePersonName(firstName, "First name");
        this.lastName = Validators.validatePersonName(lastName, "Last name");
    }

    @JsonIgnore
    public abstract AccountRole getRole();

    @JsonIgnore
    public String getFullName() {
        return (firstName + " " + lastName).trim();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = Validators.requireNonBlank(id, "Account ID");
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = Validators.validateUsername(username);
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = Validators.requireNonBlank(passwordHash, "Password hash");
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = validateRoleEmail(email);
    }

    protected abstract String validateRoleEmail(String email);

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = Validators.validatePersonName(firstName, "First name");
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = Validators.validatePersonName(lastName, "Last name");
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Account account = (Account) o;
        return Objects.equals(id, account.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
