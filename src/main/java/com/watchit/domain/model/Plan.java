package com.watchit.domain.model;

import com.watchit.domain.validation.Validators;

import java.util.Objects;

public final class Plan {
    private PlanTier tier;
    private int maxMoviesPerMonth;
    private double monthlyPrice;
    private String resolution;
    private int deviceAccess;
    private int familySharing;
    private String additionalBenefit;

    public Plan() {
    }

    public Plan(
            PlanTier tier,
            int maxMoviesPerMonth,
            double monthlyPrice,
            String resolution,
            int deviceAccess,
            int familySharing,
            String additionalBenefit
    ) {
        if (tier == null) {
            throw new IllegalArgumentException("Plan tier cannot be null.");
        }
        Validators.validateNonNegative(maxMoviesPerMonth, "Max movies per month");
        Validators.validateNonNegative(monthlyPrice, "Monthly price");
        Validators.validateNonNegative(deviceAccess, "Device access");
        Validators.validateNonNegative(familySharing, "Family sharing");

        this.tier = tier;
        this.maxMoviesPerMonth = maxMoviesPerMonth;
        this.monthlyPrice = monthlyPrice;
        this.resolution = Validators.requireNonBlank(resolution, "Resolution");
        this.deviceAccess = deviceAccess;
        this.familySharing = familySharing;
        this.additionalBenefit = additionalBenefit == null ? "" : additionalBenefit.trim();
    }

    public PlanTier getTier() {
        return tier;
    }

    public void setTier(PlanTier tier) {
        if (tier == null) {
            throw new IllegalArgumentException("Plan tier cannot be null.");
        }
        this.tier = tier;
    }

    public int getMaxMoviesPerMonth() {
        return maxMoviesPerMonth;
    }

    public void setMaxMoviesPerMonth(int maxMoviesPerMonth) {
        Validators.validateNonNegative(maxMoviesPerMonth, "Max movies per month");
        this.maxMoviesPerMonth = maxMoviesPerMonth;
    }

    public double getMonthlyPrice() {
        return monthlyPrice;
    }

    public void setMonthlyPrice(double monthlyPrice) {
        Validators.validateNonNegative(monthlyPrice, "Monthly price");
        this.monthlyPrice = monthlyPrice;
    }

    public String getResolution() {
        return resolution;
    }

    public void setResolution(String resolution) {
        this.resolution = Validators.requireNonBlank(resolution, "Resolution");
    }

    public int getDeviceAccess() {
        return deviceAccess;
    }

    public void setDeviceAccess(int deviceAccess) {
        Validators.validateNonNegative(deviceAccess, "Device access");
        this.deviceAccess = deviceAccess;
    }

    public int getFamilySharing() {
        return familySharing;
    }

    public void setFamilySharing(int familySharing) {
        Validators.validateNonNegative(familySharing, "Family sharing");
        this.familySharing = familySharing;
    }

    public String getAdditionalBenefit() {
        return additionalBenefit;
    }

    public void setAdditionalBenefit(String additionalBenefit) {
        this.additionalBenefit = additionalBenefit == null ? "" : additionalBenefit.trim();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Plan plan)) return false;
        return tier == plan.tier;
    }

    @Override
    public int hashCode() {
        return Objects.hash(tier);
    }

    @Override
    public String toString() {
        return tier.getDisplayName() + " ($" + String.format("%.2f", monthlyPrice) + "/mo)";
    }
}
