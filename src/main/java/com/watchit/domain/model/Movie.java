package com.watchit.domain.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.watchit.domain.validation.Validators;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Pure domain entity representing a movie in the WatchIt catalog.
 */
public final class Movie {
    private String id;
    private String title;
    private LocalDate releaseDate;
    private double durationMinutes;
    private double imdbScore;
    private double userRating;
    private int ratingCount;
    private int views;
    private String genre;
    private Director director;
    private List<Language> languages = new ArrayList<>();
    private List<CastMember> cast = new ArrayList<>();
    private double budget;
    private double revenue;
    private String posterUrl;
    private String country;

    public Movie() {
    }

    public Movie(
            String id,
            String title,
            LocalDate releaseDate,
            double durationMinutes,
            double imdbScore,
            String genre,
            Director director,
            double budget,
            double revenue,
            String posterUrl,
            String country
    ) {
        this.id = Validators.requireNonBlank(id, "Movie ID");
        this.title = Validators.requireNonBlank(title, "Title");
        Validators.validateNotFutureDate(releaseDate, LocalDate.now(), "Release date");
        this.releaseDate = releaseDate;
        Validators.validatePositive(durationMinutes, "Duration");
        this.durationMinutes = durationMinutes;
        Validators.validateRange(imdbScore, 0.0, 10.0, "IMDb score");
        this.imdbScore = imdbScore;
        this.genre = Validators.requireNonBlank(genre, "Genre");
        this.director = director;
        Validators.validatePositive(budget, "Budget");
        this.budget = budget;
        Validators.validateNonNegative(revenue, "Revenue");
        this.revenue = revenue;
        this.posterUrl = posterUrl == null ? "" : posterUrl.trim();
        this.country = Validators.requireNonBlank(country, "Country");
    }

    /**
     * Profitability = revenue - budget (fixes legacy inverted formula budget - revenue).
     */
    @JsonIgnore
    public double getProfitability() {
        return revenue - budget;
    }

    public void incrementViews() {
        this.views++;
    }

    public void recordRating(int rating) {
        Validators.validateRating(rating);
        double totalScore = this.userRating * this.ratingCount + rating;
        this.ratingCount++;
        this.userRating = Math.round((totalScore / this.ratingCount) * 100.0) / 100.0;
    }

    public void addLanguage(Language language) {
        if (language == null) {
            throw new IllegalArgumentException("Language cannot be null.");
        }
        if (!languages.contains(language)) {
            languages.add(language);
        }
    }

    public void addCastMember(CastMember castMember) {
        if (castMember == null) {
            throw new IllegalArgumentException("Cast member cannot be null.");
        }
        if (!cast.contains(castMember)) {
            cast.add(castMember);
        }
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = Validators.requireNonBlank(id, "Movie ID");
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = Validators.requireNonBlank(title, "Title");
    }

    public LocalDate getReleaseDate() {
        return releaseDate;
    }

    public void setReleaseDate(LocalDate releaseDate) {
        Validators.validateNotFutureDate(releaseDate, LocalDate.now(), "Release date");
        this.releaseDate = releaseDate;
    }

    public double getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(double durationMinutes) {
        Validators.validatePositive(durationMinutes, "Duration");
        this.durationMinutes = durationMinutes;
    }

    public double getImdbScore() {
        return imdbScore;
    }

    public void setImdbScore(double imdbScore) {
        Validators.validateRange(imdbScore, 0.0, 10.0, "IMDb score");
        this.imdbScore = imdbScore;
    }

    public double getUserRating() {
        return userRating;
    }

    public void setUserRating(double userRating) {
        Validators.validateRange(userRating, 0.0, 5.0, "User rating");
        this.userRating = userRating;
    }

    public int getRatingCount() {
        return ratingCount;
    }

    public void setRatingCount(int ratingCount) {
        Validators.validateNonNegative(ratingCount, "Rating count");
        this.ratingCount = ratingCount;
    }

    public int getViews() {
        return views;
    }

    public void setViews(int views) {
        Validators.validateNonNegative(views, "Views");
        this.views = views;
    }

    public String getGenre() {
        return genre;
    }

    public void setGenre(String genre) {
        this.genre = Validators.requireNonBlank(genre, "Genre");
    }

    public Director getDirector() {
        return director;
    }

    public void setDirector(Director director) {
        this.director = director;
    }

    public List<Language> getLanguages() {
        return Collections.unmodifiableList(languages);
    }

    public void setLanguages(List<Language> languages) {
        this.languages = languages == null ? new ArrayList<>() : new ArrayList<>(languages);
    }

    public List<CastMember> getCast() {
        return Collections.unmodifiableList(cast);
    }

    public void setCast(List<CastMember> cast) {
        this.cast = cast == null ? new ArrayList<>() : new ArrayList<>(cast);
    }

    public double getBudget() {
        return budget;
    }

    public void setBudget(double budget) {
        Validators.validatePositive(budget, "Budget");
        this.budget = budget;
    }

    public double getRevenue() {
        return revenue;
    }

    public void setRevenue(double revenue) {
        Validators.validateNonNegative(revenue, "Revenue");
        this.revenue = revenue;
    }

    public String getPosterUrl() {
        return posterUrl;
    }

    public void setPosterUrl(String posterUrl) {
        this.posterUrl = posterUrl == null ? "" : posterUrl.trim();
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = Validators.requireNonBlank(country, "Country");
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Movie movie)) return false;
        return Objects.equals(id, movie.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return title + " [" + id + "] (" + genre + ", IMDb " + imdbScore + ")";
    }
}
