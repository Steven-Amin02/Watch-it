package com.watchit.service;

import com.watchit.domain.model.Account;
import com.watchit.domain.model.AccountRole;
import com.watchit.domain.model.PaymentCard;
import com.watchit.domain.model.PaymentTransaction;
import com.watchit.domain.model.Plan;
import com.watchit.domain.model.PlanTier;
import com.watchit.domain.model.Subscription;
import com.watchit.domain.model.User;
import com.watchit.exception.AuthorizationException;
import com.watchit.exception.ResourceNotFoundException;
import com.watchit.exception.SubscriptionException;
import com.watchit.repository.PlanRepository;
import com.watchit.repository.UserRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Manages subscription plans, user subscriptions, renewals, notifications, and admin plan modifications.
 */
public final class SubscriptionService {
    private final UserRepository userRepository;
    private final PlanRepository planRepository;
    private final PaymentService paymentService;
    private final Clock clock;

    public SubscriptionService(
            UserRepository userRepository,
            PlanRepository planRepository,
            PaymentService paymentService,
            Clock clock
    ) {
        this.userRepository = Objects.requireNonNull(userRepository);
        this.planRepository = Objects.requireNonNull(planRepository);
        this.paymentService = Objects.requireNonNull(paymentService);
        this.clock = Objects.requireNonNull(clock);
    }

    public record PlanUpdateRequest(
            Integer maxMoviesPerMonth,
            Double monthlyPrice,
            String resolution,
            Integer deviceAccess,
            Integer familySharing,
            String additionalBenefit
    ) {
    }

    public record SubscriptionStatusReport(
            PlanTier tier,
            Plan plan,
            boolean active,
            boolean expired,
            boolean expiringSoon,
            long daysRemaining,
            int moviesWatched,
            int moviesRemaining,
            LocalDate startDate,
            LocalDate expirationDate,
            boolean autoRenew,
            List<String> notifications
    ) {
    }

    public record SubscriptionChangeResult(User user, Plan plan, PaymentTransaction receipt) {
    }

    public List<Plan> getAllPlans() {
        return planRepository.findAll().stream()
                .sorted(Comparator.comparingInt(p -> p.getTier().ordinal()))
                .toList();
    }

    public Plan getPlan(PlanTier tier) {
        return planRepository.findById(tier)
                .orElseThrow(() -> new ResourceNotFoundException("Plan not found for tier: " + tier));
    }

    public SubscriptionStatusReport checkStatus(String userId) {
        User user = getUser(userId);
        Subscription sub = user.getSubscription();
        Plan plan = getPlan(sub.getPlanTier());
        LocalDate today = LocalDate.now(clock);

        boolean active = sub.isActive(today);
        boolean expired = sub.isExpired(today);
        boolean expiringSoon = active && sub.isExpiringSoon(today);
        long daysRemaining = active ? sub.daysUntilExpiration(today) : 0;
        int watched = sub.getMoviesWatchedThisCycle();
        int remaining = active ? Math.max(0, plan.getMaxMoviesPerMonth() - watched) : 0;

        List<String> notifications = new ArrayList<>();
        if (!sub.hasPaidPlan()) {
            notifications.add("You are currently on the Non-plan. Subscribe to start watching movies.");
        } else if (expired) {
            notifications.add("Your " + plan.getTier().getDisplayName() + " subscription expired on " + sub.getExpirationDate() + ". Renew to continue watching.");
        } else {
            if (expiringSoon) {
                if (daysRemaining == 0) {
                    notifications.add("Notice: Your subscription expires today (" + sub.getExpirationDate() + ").");
                } else {
                    notifications.add("Notice: Your subscription will expire in " + daysRemaining + " day(s) on " + sub.getExpirationDate() + ".");
                }
            }
            if (remaining == 0) {
                notifications.add("Monthly quota reached (" + plan.getMaxMoviesPerMonth() + " movies). Consider upgrading your plan.");
            } else if (remaining == 1) {
                notifications.add("Usage reminder: You have only 1 movie remaining this billing cycle.");
            }
        }

        return new SubscriptionStatusReport(
                sub.getPlanTier(),
                plan,
                active,
                expired,
                expiringSoon,
                daysRemaining,
                watched,
                remaining,
                sub.getStartDate(),
                sub.getExpirationDate(),
                sub.isAutoRenew(),
                List.copyOf(notifications)
        );
    }

    public SubscriptionChangeResult subscribeOrChangePlan(
            String userId,
            PlanTier targetTier,
            PaymentCard card,
            boolean autoRenew
    ) {
        if (targetTier == null || !targetTier.isPaidPlan()) {
            throw new SubscriptionException("Select a paid plan (BASIC, STANDARD, or PREMIUM). To cancel, use Cancel Subscription.");
        }

        User user = getUser(userId);
        LocalDate today = LocalDate.now(clock);
        Subscription current = user.getSubscription();

        if (current.getPlanTier() == targetTier && current.isActive(today)) {
            throw new SubscriptionException("You already have an active " + targetTier.getDisplayName() + " subscription.");
        }

        Plan targetPlan = getPlan(targetTier);
        String description = current.hasPaidPlan()
                ? "Plan change from " + current.getPlanTier().getDisplayName() + " to " + targetTier.getDisplayName()
                : "New " + targetTier.getDisplayName() + " subscription";

        PaymentTransaction receipt = paymentService.processCardPayment(
                userId,
                targetTier,
                targetPlan.getMonthlyPrice(),
                card,
                description
        );

        user.setSubscription(Subscription.active(targetTier, today, autoRenew));
        User saved = userRepository.save(user);
        return new SubscriptionChangeResult(saved, targetPlan, receipt);
    }

    public SubscriptionChangeResult renewSubscription(String userId, PaymentCard card) {
        User user = getUser(userId);
        Subscription sub = user.getSubscription();
        if (!sub.hasPaidPlan()) {
            throw new SubscriptionException("Cannot renew a Non-plan account. Choose a paid subscription plan first.");
        }

        Plan plan = getPlan(sub.getPlanTier());
        PaymentTransaction receipt = paymentService.processCardPayment(
                userId,
                plan.getTier(),
                plan.getMonthlyPrice(),
                card,
                "Renewal for " + plan.getTier().getDisplayName() + " subscription"
        );

        sub.resetCycle(LocalDate.now(clock));
        User saved = userRepository.save(user);
        return new SubscriptionChangeResult(saved, plan, receipt);
    }

    public User cancelSubscription(String userId) {
        User user = getUser(userId);
        if (!user.getSubscription().hasPaidPlan()) {
            throw new SubscriptionException("You are already on the Non-plan and have no active subscription to cancel.");
        }
        user.setSubscription(Subscription.none());
        return userRepository.save(user);
    }

    public User toggleAutoRenew(String userId, boolean autoRenew) {
        User user = getUser(userId);
        if (!user.getSubscription().hasPaidPlan()) {
            throw new SubscriptionException("Auto-renewal applies only to paid plans.");
        }
        user.getSubscription().setAutoRenew(autoRenew);
        return userRepository.save(user);
    }

    /**
     * Admin-only operation to modify plan terms. Fixes the legacy bug where regular users could alter global plans.
     */
    public Plan updatePlan(Account actor, PlanTier tier, PlanUpdateRequest request) {
        Objects.requireNonNull(actor, "Actor cannot be null");
        if (actor.getRole() != AccountRole.ADMIN) {
            throw new AuthorizationException("Only administrators can modify subscription plan configurations.");
        }
        Objects.requireNonNull(request, "PlanUpdateRequest cannot be null");

        Plan plan = getPlan(tier);
        if (request.maxMoviesPerMonth() != null) {
            plan.setMaxMoviesPerMonth(request.maxMoviesPerMonth());
        }
        if (request.monthlyPrice() != null) {
            plan.setMonthlyPrice(request.monthlyPrice());
        }
        if (request.resolution() != null && !request.resolution().isBlank()) {
            plan.setResolution(request.resolution());
        }
        if (request.deviceAccess() != null) {
            plan.setDeviceAccess(request.deviceAccess());
        }
        if (request.familySharing() != null) {
            plan.setFamilySharing(request.familySharing());
        }
        if (request.additionalBenefit() != null) {
            plan.setAdditionalBenefit(request.additionalBenefit());
        }
        return planRepository.save(plan);
    }

    /**
     * Dynamically counts subscriptions by tier across persisted users (replaces broken static counters).
     */
    public Map<PlanTier, Long> getSubscriptionCountsByTier() {
        Map<PlanTier, Long> counts = new EnumMap<>(PlanTier.class);
        for (PlanTier tier : PlanTier.values()) {
            counts.put(tier, 0L);
        }
        for (User user : userRepository.findAll()) {
            PlanTier tier = user.getSubscription().getPlanTier();
            counts.merge(tier, 1L, Long::sum);
        }
        return counts;
    }

    private User getUser(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));
    }
}
