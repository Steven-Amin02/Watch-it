package com.watchit.domain.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.watchit.domain.validation.Validators;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Per-user subscription state. Fixes the legacy static MoviesWatched bug and Date equality issues.
 */
public final class Subscription {
    public static final int BILLING_CYCLE_DAYS = 30;
    public static final int EXPIRATION_WARNING_DAYS = 3;

    private PlanTier planTier = PlanTier.NONE;
    private LocalDate startDate;
    private LocalDate expirationDate;
    private int moviesWatchedThisCycle;
    private boolean autoRenew;

    public Subscription() {
    }

    public Subscription(PlanTier planTier, LocalDate startDate, LocalDate expirationDate, int moviesWatchedThisCycle, boolean autoRenew) {
        this.planTier = planTier == null ? PlanTier.NONE : planTier;
        this.startDate = startDate;
        this.expirationDate = expirationDate;
        Validators.validateNonNegative(moviesWatchedThisCycle, "Movies watched");
        this.moviesWatchedThisCycle = moviesWatchedThisCycle;
        this.autoRenew = autoRenew;
    }

    public static Subscription none() {
        return new Subscription(PlanTier.NONE, null, null, 0, false);
    }

    public static Subscription active(PlanTier tier, LocalDate startDate, boolean autoRenew) {
        if (tier == null || !tier.isPaidPlan()) {
            return none();
        }
        return new Subscription(tier, startDate, startDate.plusDays(BILLING_CYCLE_DAYS), 0, autoRenew);
    }

    @JsonIgnore
    public boolean hasPaidPlan() {
        return planTier != null && planTier.isPaidPlan();
    }

    @JsonIgnore
    public boolean isExpired(LocalDate today) {
        if (!hasPaidPlan() || expirationDate == null) {
            return false;
        }
        return today.isAfter(expirationDate);
    }

    @JsonIgnore
    public boolean isActive(LocalDate today) {
        return hasPaidPlan() && expirationDate != null && !today.isAfter(expirationDate);
    }

    @JsonIgnore
    public long daysUntilExpiration(LocalDate today) {
        if (!hasPaidPlan() || expirationDate == null) {
            return -1;
        }
        return ChronoUnit.DAYS.between(today, expirationDate);
    }

    @JsonIgnore
    public boolean isExpiringSoon(LocalDate today) {
        long daysLeft = daysUntilExpiration(today);
        return daysLeft >= 0 && daysLeft <= EXPIRATION_WARNING_DAYS;
    }

    public void incrementMoviesWatched() {
        this.moviesWatchedThisCycle++;
    }

    public void resetCycle(LocalDate newStartDate) {
        this.startDate = newStartDate;
        this.expirationDate = newStartDate.plusDays(BILLING_CYCLE_DAYS);
        this.moviesWatchedThisCycle = 0;
    }

    public PlanTier getPlanTier() {
        return planTier;
    }

    public void setPlanTier(PlanTier planTier) {
        this.planTier = planTier == null ? PlanTier.NONE : planTier;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getExpirationDate() {
        return expirationDate;
    }

    public void setExpirationDate(LocalDate expirationDate) {
        this.expirationDate = expirationDate;
    }

    public int getMoviesWatchedThisCycle() {
        return moviesWatchedThisCycle;
    }

    public void setMoviesWatchedThisCycle(int moviesWatchedThisCycle) {
        Validators.validateNonNegative(moviesWatchedThisCycle, "Movies watched");
        this.moviesWatchedThisCycle = moviesWatchedThisCycle;
    }

    public boolean isAutoRenew() {
        return autoRenew;
    }

    public void setAutoRenew(boolean autoRenew) {
        this.autoRenew = autoRenew;
    }
}
