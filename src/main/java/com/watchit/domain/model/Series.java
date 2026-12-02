package com.watchit.domain.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.watchit.domain.validation.Validators;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Represents a curated movie series or franchise grouping ordered movie IDs.
 */
public final class Series {
    private String id;
    private String name;
    private String description;
    private LocalDate releaseDate;
    private Set<String> movieIds = new LinkedHashSet<>();

    public Series() {
    }

    public Series(String id, String name, String description, LocalDate releaseDate) {
        this.id = Validators.requireNonBlank(id, "Series ID");
        this.name = Validators.requireNonBlank(name, "Series name");
        this.description = description == null ? "" : description.trim();
        Validators.validateNotFutureDate(releaseDate, LocalDate.now(), "Series release date");
        this.releaseDate = releaseDate;
    }

    public boolean addMovieId(String movieId) {
        return movieIds.add(Validators.requireNonBlank(movieId, "Movie ID"));
    }

    public boolean removeMovieId(String movieId) {
        return movieIds.remove(movieId);
    }

    @JsonIgnore
    public int getMovieCount() {
        return movieIds.size();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = Validators.requireNonBlank(id, "Series ID");
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = Validators.requireNonBlank(name, "Series name");
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description == null ? "" : description.trim();
    }

    public LocalDate getReleaseDate() {
        return releaseDate;
    }

    public void setReleaseDate(LocalDate releaseDate) {
        Validators.validateNotFutureDate(releaseDate, LocalDate.now(), "Series release date");
        this.releaseDate = releaseDate;
    }

    public List<String> getMovieIds() {
        return Collections.unmodifiableList(new ArrayList<>(movieIds));
    }

    public void setMovieIds(List<String> movieIds) {
        this.movieIds = new LinkedHashSet<>();
        if (movieIds != null) {
            for (String movieId : movieIds) {
                if (movieId != null && !movieId.isBlank()) {
                    this.movieIds.add(movieId.trim());
                }
            }
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Series series)) return false;
        return Objects.equals(id, series.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return name + " [" + id + "] (" + getMovieCount() + " movies)";
    }
}
