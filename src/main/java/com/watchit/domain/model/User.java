package com.watchit.domain.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.watchit.domain.validation.Validators;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class User extends Account {
    private Subscription subscription = Subscription.none();
    private Set<String> toWatchMovieIds = new LinkedHashSet<>();

    public User() {
        super();
    }

    public User(String id, String username, String passwordHash, String email, String firstName, String lastName) {
        super(id, username, passwordHash, Validators.validateUserEmail(email), firstName, lastName);
        this.subscription = Subscription.none();
        this.toWatchMovieIds = new LinkedHashSet<>();
    }

    @Override
    @JsonIgnore
    public AccountRole getRole() {
        return AccountRole.USER;
    }

    @Override
    protected String validateRoleEmail(String email) {
        return Validators.validateUserEmail(email);
    }

    public Subscription getSubscription() {
        if (subscription == null) {
            subscription = Subscription.none();
        }
        return subscription;
    }

    public void setSubscription(Subscription subscription) {
        this.subscription = subscription == null ? Subscription.none() : subscription;
    }

    public List<String> getToWatchMovieIds() {
        return Collections.unmodifiableList(new ArrayList<>(toWatchMovieIds));
    }

    public void setToWatchMovieIds(List<String> movieIds) {
        this.toWatchMovieIds = new LinkedHashSet<>();
        if (movieIds != null) {
            for (String movieId : movieIds) {
                if (movieId != null && !movieId.isBlank()) {
                    this.toWatchMovieIds.add(movieId.trim());
                }
            }
        }
    }

    public boolean addToWatchMovie(String movieId) {
        return toWatchMovieIds.add(Validators.requireNonBlank(movieId, "Movie ID"));
    }

    public boolean removeToWatchMovie(String movieId) {
        return toWatchMovieIds.remove(movieId);
    }

    @Override
    public String toString() {
        return "User{id='" + getId() + "', username='" + getUsername() + "', plan=" + getSubscription().getPlanTier() + "}";
    }
}
