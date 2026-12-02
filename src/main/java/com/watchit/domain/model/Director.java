package com.watchit.domain.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.watchit.domain.validation.Validators;

import java.time.LocalDate;
import java.time.Period;
import java.util.Objects;

public final class Director {
    private String firstName;
    private String lastName;
    private String nationality;
    private LocalDate dateOfBirth;
    private String gender;
    private String socialMediaUrl;

    public Director() {
    }

    public Director(
            String firstName,
            String lastName,
            String nationality,
            LocalDate dateOfBirth,
            String gender,
            String socialMediaUrl
    ) {
        this.firstName = Validators.validatePersonName(firstName, "Director first name");
        this.lastName = Validators.validatePersonName(lastName, "Director last name");
        this.nationality = Validators.requireNonBlank(nationality, "Director nationality");
        if (dateOfBirth != null) {
            Validators.validateNotFutureDate(dateOfBirth, LocalDate.now(), "Director date of birth");
        }
        this.dateOfBirth = dateOfBirth;
        this.gender = gender == null ? "Unspecified" : gender.trim();
        this.socialMediaUrl = Validators.validateOptionalUrl(socialMediaUrl, "Director social media URL");
    }

    @JsonIgnore
    public String getFullName() {
        String f = firstName == null ? "" : firstName;
        String l = lastName == null ? "" : lastName;
        return (f + " " + l).trim();
    }

    @JsonIgnore
    public Integer computeAge(LocalDate referenceDate) {
        if (dateOfBirth == null || referenceDate == null || dateOfBirth.isAfter(referenceDate)) {
            return null;
        }
        return Period.between(dateOfBirth, referenceDate).getYears();
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = Validators.validatePersonName(firstName, "Director first name");
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = Validators.validatePersonName(lastName, "Director last name");
    }

    public String getNationality() {
        return nationality;
    }

    public void setNationality(String nationality) {
        this.nationality = Validators.requireNonBlank(nationality, "Director nationality");
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        if (dateOfBirth != null) {
            Validators.validateNotFutureDate(dateOfBirth, LocalDate.now(), "Director date of birth");
        }
        this.dateOfBirth = dateOfBirth;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender == null ? "Unspecified" : gender.trim();
    }

    public String getSocialMediaUrl() {
        return socialMediaUrl;
    }

    public void setSocialMediaUrl(String socialMediaUrl) {
        this.socialMediaUrl = Validators.validateOptionalUrl(socialMediaUrl, "Director social media URL");
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Director director)) return false;
        return Objects.equals(firstName, director.firstName)
                && Objects.equals(lastName, director.lastName)
                && Objects.equals(dateOfBirth, director.dateOfBirth);
    }

    @Override
    public int hashCode() {
        return Objects.hash(firstName, lastName, dateOfBirth);
    }

    @Override
    public String toString() {
        return getFullName() + (nationality != null && !nationality.isBlank() ? " (" + nationality + ")" : "");
    }
}
