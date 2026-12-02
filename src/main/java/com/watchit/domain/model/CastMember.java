package com.watchit.domain.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.watchit.domain.validation.Validators;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class CastMember {
    private String firstName;
    private String lastName;
    private LocalDate dateOfBirth;
    private String gender;
    private String nationality;
    private List<String> awards = new ArrayList<>();
    private List<String> socialMediaLinks = new ArrayList<>();

    public CastMember() {
    }

    public CastMember(
            String firstName,
            String lastName,
            LocalDate dateOfBirth,
            String gender,
            String nationality
    ) {
        this.firstName = Validators.validatePersonName(firstName, "Cast first name");
        this.lastName = Validators.validatePersonName(lastName, "Cast last name");
        if (dateOfBirth != null) {
            Validators.validateNotFutureDate(dateOfBirth, LocalDate.now(), "Cast date of birth");
        }
        this.dateOfBirth = dateOfBirth;
        this.gender = gender == null ? "Unspecified" : gender.trim();
        this.nationality = Validators.requireNonBlank(nationality, "Cast nationality");
    }

    @JsonIgnore
    public String getFullName() {
        String f = firstName == null ? "" : firstName;
        String l = lastName == null ? "" : lastName;
        return (f + " " + l).trim();
    }

    public void addAward(String award) {
        awards.add(Validators.requireNonBlank(award, "Award"));
    }

    public void addSocialMediaLink(String link) {
        String valid = Validators.validateOptionalUrl(link, "Social media link");
        if (!valid.isEmpty()) {
            socialMediaLinks.add(valid);
        }
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = Validators.validatePersonName(firstName, "Cast first name");
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = Validators.validatePersonName(lastName, "Cast last name");
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        if (dateOfBirth != null) {
            Validators.validateNotFutureDate(dateOfBirth, LocalDate.now(), "Cast date of birth");
        }
        this.dateOfBirth = dateOfBirth;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender == null ? "Unspecified" : gender.trim();
    }

    public String getNationality() {
        return nationality;
    }

    public void setNationality(String nationality) {
        this.nationality = Validators.requireNonBlank(nationality, "Cast nationality");
    }

    public List<String> getAwards() {
        return Collections.unmodifiableList(awards);
    }

    public void setAwards(List<String> awards) {
        this.awards = awards == null ? new ArrayList<>() : new ArrayList<>(awards);
    }

    public List<String> getSocialMediaLinks() {
        return Collections.unmodifiableList(socialMediaLinks);
    }

    public void setSocialMediaLinks(List<String> socialMediaLinks) {
        this.socialMediaLinks = socialMediaLinks == null ? new ArrayList<>() : new ArrayList<>(socialMediaLinks);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CastMember that)) return false;
        return Objects.equals(firstName, that.firstName)
                && Objects.equals(lastName, that.lastName)
                && Objects.equals(dateOfBirth, that.dateOfBirth);
    }

    @Override
    public int hashCode() {
        return Objects.hash(firstName, lastName, dateOfBirth);
    }

    @Override
    public String toString() {
        return getFullName();
    }
}
