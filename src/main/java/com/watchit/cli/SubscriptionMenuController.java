package com.watchit.cli;

import com.watchit.domain.model.PaymentCard;
import com.watchit.domain.model.PaymentTransaction;
import com.watchit.domain.model.Plan;
import com.watchit.domain.model.PlanTier;
import com.watchit.domain.model.User;
import com.watchit.domain.validation.Validators;
import com.watchit.exception.ValidationException;
import com.watchit.exception.WatchItException;
import com.watchit.service.PaymentService;
import com.watchit.service.SubscriptionService;

import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;

/**
 * Handles subscription overview, visual plan comparison, guided card checkout,
 * inline recovery checkout, renewals, and billing history.
 */
public final class SubscriptionMenuController {
    private static final List<PlanTier> PAID_TIERS = List.of(PlanTier.BASIC, PlanTier.STANDARD, PlanTier.PREMIUM);

    private final ConsoleIO io;
    private final SubscriptionService subscriptionService;
    private final PaymentService paymentService;
    private final Clock clock;

    public SubscriptionMenuController(
            ConsoleIO io,
            SubscriptionService subscriptionService,
            PaymentService paymentService,
            Clock clock
    ) {
        this.io = Objects.requireNonNull(io);
        this.subscriptionService = Objects.requireNonNull(subscriptionService);
        this.paymentService = Objects.requireNonNull(paymentService);
        this.clock = Objects.requireNonNull(clock);
    }

    public String formatCompactStatusBar(User user) {
        SubscriptionService.SubscriptionStatusReport report = subscriptionService.checkStatus(user.getId());
        ConsoleTheme t = io.theme();
        ConsoleSymbols s = io.symbols();
        String pipe = t.dim(" " + s.pipe() + " ");
        String userPart = t.success(s.onlineDot()) + " " + t.highlight(user.getUsername());
        String planPart;
        if (!report.tier().isPaidPlan()) {
            planPart = t.warning("Non-plan");
        } else if (report.expired()) {
            planPart = t.error(report.tier().getDisplayName() + " (EXPIRED)");
        } else {
            planPart = t.accent(report.tier().getDisplayName())
                    + t.dim(" " + s.dot() + " " + report.daysRemaining() + "d left");
        }
        String quotaPart = "Quota " + t.progressBar(report.moviesWatched(), report.plan().getMaxMoviesPerMonth(), 10);
        String listPart = t.dim("Saved: " + user.getToWatchMovieIds().size());
        return userPart + pipe + planPart + pipe + quotaPart + pipe + listPart;
    }

    public void printNotifications(String userId) {
        SubscriptionService.SubscriptionStatusReport report = subscriptionService.checkStatus(userId);
        for (String notice : report.notifications()) {
            io.printWarning(notice);
        }
    }

    public void showMenu(User user) {
        String userId = user.getId();
        ConsoleSymbols s = io.symbols();
        while (true) {
            SubscriptionService.SubscriptionStatusReport report = subscriptionService.checkStatus(userId);
            io.printScreenHeader("Home " + s.crumb() + " Subscription & Billing", buildBillingStatusLine(user, report));
            printCurrentPlanCard(report);

            io.println();
            io.printMenuOption("1", "Compare All Plans", "See limits, resolution, and pricing");
            io.printMenuOption("2", report.tier().isPaidPlan() ? "Change / Upgrade Plan" : "Subscribe to a Plan",
                    "Instant activation with card checkout");
            if (report.tier().isPaidPlan()) {
                io.printMenuOption("3", "Renew Current Plan", "Start a fresh 30-day cycle and reset quota");
                io.printMenuOption("4", report.autoRenew() ? "Disable Auto-Renewal" : "Enable Auto-Renewal",
                        "Currently " + (report.autoRenew() ? "ON" : "OFF"));
                io.printMenuOption("5", "Cancel Subscription", "Revert to Non-plan");
            }
            io.printMenuOption("6", "Billing & Payment History", "View masked card receipts");
            io.printMenuOption("0", s.back() + " Back to Home", null);

            io.println();
            int choice = io.readIntInRange("  Choose option: ", 0, 6);
            try {
                switch (choice) {
                    case 1 -> {
                        io.printSectionTitle("WatchIt Plans");
                        io.printPlansTable(subscriptionService.getAllPlans(), report.tier());
                        io.pause();
                    }
                    case 2 -> quickCheckoutFlow(userId);
                    case 3 -> {
                        if (!report.tier().isPaidPlan()) {
                            io.printWarning("Subscribe to a paid plan first.");
                        } else {
                            renewFlow(userId, report.plan());
                        }
                    }
                    case 4 -> {
                        if (!report.tier().isPaidPlan()) {
                            io.printWarning("Auto-renewal applies only to paid plans.");
                        } else {
                            boolean next = !report.autoRenew();
                            subscriptionService.toggleAutoRenew(userId, next);
                            io.printSuccess("Auto-renewal turned " + (next ? "ON." : "OFF."));
                        }
                    }
                    case 5 -> {
                        if (!report.tier().isPaidPlan()) {
                            io.printWarning("You have no active paid subscription to cancel.");
                        } else if (io.readYesNo("  Cancel your " + report.tier().getDisplayName() + " plan?", false)) {
                            subscriptionService.cancelSubscription(userId);
                            io.printSuccess("Subscription cancelled. Account reverted to Non-plan.");
                        }
                    }
                    case 6 -> showPaymentHistory(userId);
                    case 0 -> {
                        return;
                    }
                }
            } catch (ConsoleIO.FormCancelledException e) {
                io.printInfo("Cancelled.");
            } catch (WatchItException ex) {
                io.printError(ex.getMessage());
            }
        }
    }

    /**
     * Guided checkout usable both from the Billing menu and inline when playback requires a plan/upgrade.
     *
     * @return true if a subscription change/renewal completed successfully
     */
    public boolean quickCheckoutFlow(String userId) {
        SubscriptionService.SubscriptionStatusReport current = subscriptionService.checkStatus(userId);
        io.printSectionTitle("Select a Subscription Plan");
        io.printPlansTable(subscriptionService.getAllPlans(), current.tier());

        ConsoleSymbols s = io.symbols();
        String sep = " " + s.dot() + " ";
        io.println();
        for (int i = 0; i < PAID_TIERS.size(); i++) {
            PlanTier tier = PAID_TIERS.get(i);
            Plan p = subscriptionService.getPlan(tier);
            String note = (tier == current.tier() && current.active())
                    ? "Current active plan"
                    : String.format("$%.2f/mo%s%d movies%s%s", p.getMonthlyPrice(), sep, p.getMaxMoviesPerMonth(), sep, p.getResolution());
            io.printMenuOption(String.valueOf(i + 1), tier.getDisplayName(), note);
        }
        io.printMenuOption("0", s.back() + " Cancel", null);

        int pick = io.readIntInRange("\n  Select plan [0-3]: ", 0, 3);
        if (pick == 0) {
            return false;
        }
        PlanTier targetTier = PAID_TIERS.get(pick - 1);
        Plan targetPlan = subscriptionService.getPlan(targetTier);

        if (targetTier == current.tier() && current.active()) {
            io.printWarning("You already have an active " + targetTier.getDisplayName() + " plan.");
            if (current.moviesRemaining() == 0 && io.readYesNo("  Renew now to reset your monthly movie quota?", true)) {
                return renewFlow(userId, targetPlan);
            }
            return false;
        }

        boolean autoRenew = io.readYesNo("  Enable automatic monthly renewal?", true);
        PaymentCard card = promptValidatedCard(targetPlan.getMonthlyPrice());

        SubscriptionService.SubscriptionChangeResult result =
                subscriptionService.subscribeOrChangePlan(userId, targetTier, card, autoRenew);
        printReceiptCard(result);
        io.pause();
        return true;
    }

    private boolean renewFlow(String userId, Plan plan) {
        io.printSectionTitle("Renew " + plan.getTier().getDisplayName() + " Plan");
        PaymentCard card = promptValidatedCard(plan.getMonthlyPrice());
        SubscriptionService.SubscriptionChangeResult result = subscriptionService.renewSubscription(userId, card);
        printReceiptCard(result);
        io.pause();
        return true;
    }

    private PaymentCard promptValidatedCard(double amount) {
        ConsoleSymbols s = io.symbols();
        io.println();
        io.println("  " + io.theme().highlight("Card Checkout") + io.theme().dim(" " + s.dot() + " Total due: ")
                + io.theme().gold(String.format("$%.2f", amount))
                + io.theme().dim(" (type 'cancel' at any prompt to abort)"));
        io.printDivider();

        String cardNumber;
        while (true) {
            String raw = io.readCancelableNonBlank("  16-digit Visa/Mastercard Number: ");
            try {
                Validators.detectAndValidateCardNumber(raw);
                cardNumber = raw;
                break;
            } catch (ValidationException ex) {
                io.printError(ex.getMessage());
            }
        }

        String holder = io.readCancelableNonBlank("  Cardholder Name: ");

        String cvv;
        while (true) {
            String raw = io.readCancelableNonBlank("  3-digit CVV: ");
            try {
                Validators.validateCvv(raw);
                cvv = raw;
                break;
            } catch (ValidationException ex) {
                io.printError(ex.getMessage());
            }
        }

        YearMonth expiry;
        while (true) {
            YearMonth parsed = io.readCardExpiry("  Expiry (MM/yy or yyyy-MM): ");
            try {
                Validators.validateCardExpiry(parsed, YearMonth.now(clock));
                expiry = parsed;
                break;
            } catch (ValidationException ex) {
                io.printError(ex.getMessage());
            }
        }

        return new PaymentCard(cardNumber, holder, cvv, expiry);
    }

    private void printCurrentPlanCard(SubscriptionService.SubscriptionStatusReport report) {
        ConsoleTheme t = io.theme();
        ConsoleSymbols s = io.symbols();
        String sep = " " + s.dot() + " ";
        io.println();
        String statusBadge = !report.tier().isPaidPlan()
                ? t.warning("INACTIVE")
                : (report.expired() ? t.error("EXPIRED") : t.success("ACTIVE"));
        io.printf("  Plan: %s (%s)%s$%.2f/mo%s%s%s%d devices%n",
                t.highlight(report.tier().getDisplayName()),
                statusBadge,
                sep,
                report.plan().getMonthlyPrice(),
                sep,
                report.plan().getResolution(),
                sep,
                report.plan().getDeviceAccess());
        io.println("  Quota: " + t.progressBar(report.moviesWatched(), report.plan().getMaxMoviesPerMonth(), 16)
                + t.dim(" (" + report.moviesRemaining() + " remaining)"));
        if (report.expirationDate() != null) {
            io.printf("  Cycle: %s %s %s%sAuto-Renew: %s%n",
                    report.startDate(),
                    s.arrow(),
                    report.expirationDate(),
                    sep,
                    report.autoRenew() ? t.success("ON") : t.dim("OFF"));
        }
        for (String notice : report.notifications()) {
            io.printWarning(notice);
        }
    }

    private void printReceiptCard(SubscriptionService.SubscriptionChangeResult result) {
        PaymentTransaction tx = result.receipt();
        io.println();
        io.printSuccess("Payment Approved & Plan Activated!");
        io.printDivider();
        io.printf("  %-16s %s%n", "Receipt ID:", tx.id());
        io.printf("  %-16s %s ($%.2f/mo)%n", "Plan:", result.plan().getTier().getDisplayName(), tx.amount());
        io.printf("  %-16s %s (%s)%n", "Card Charged:", tx.maskedCardNumber(),
                tx.cardBrand() != null ? tx.cardBrand().getDisplayName() : "Card");
        io.printf("  %-16s %s%n", "Valid Until:", result.user().getSubscription().getExpirationDate());
        io.printDivider();
    }

    private void showPaymentHistory(String userId) {
        io.printSectionTitle("Payment History");
        List<PaymentTransaction> history = paymentService.getTransactionsForUser(userId);
        if (history.isEmpty()) {
            io.printInfo("No payment transactions on record yet.");
            io.pause();
            return;
        }
        io.printf("  %-14s %-10s %-9s %-11s %-21s %-12s%n",
                "Receipt", "Plan", "Amount", "Status", "Card", "Date");
        io.printDivider();
        for (PaymentTransaction tx : history) {
            io.printf("  %-14s %-10s $%-8.2f %-11s %-21s %-12s%n",
                    tx.id(),
                    tx.planTier().getDisplayName(),
                    tx.amount(),
                    tx.status(),
                    tx.maskedCardNumber(),
                    tx.processedAt().toLocalDate());
        }
        io.printDivider();
        io.pause();
    }

    private String buildBillingStatusLine(User user, SubscriptionService.SubscriptionStatusReport report) {
        ConsoleSymbols s = io.symbols();
        return io.theme().dim("Account: ") + io.theme().highlight(user.getUsername())
                + io.theme().dim("  " + s.pipe() + "  Current Tier: ") + io.theme().accent(report.tier().getDisplayName());
    }
}
