package com.watchit.cli;

import com.watchit.domain.model.PaymentCard;
import com.watchit.domain.model.PaymentTransaction;
import com.watchit.domain.model.PlanTier;
import com.watchit.domain.model.User;
import com.watchit.exception.WatchItException;
import com.watchit.service.PaymentService;
import com.watchit.service.SubscriptionService;

import java.time.YearMonth;
import java.util.List;
import java.util.Objects;

/**
 * Handles interactive subscription selection, checkout payments, renewals, and billing history.
 */
public final class SubscriptionMenuController {
    private final ConsoleIO io;
    private final SubscriptionService subscriptionService;
    private final PaymentService paymentService;

    public SubscriptionMenuController(
            ConsoleIO io,
            SubscriptionService subscriptionService,
            PaymentService paymentService
    ) {
        this.io = Objects.requireNonNull(io);
        this.subscriptionService = Objects.requireNonNull(subscriptionService);
        this.paymentService = Objects.requireNonNull(paymentService);
    }

    public void showMenu(User user) {
        while (true) {
            io.printHeader("Subscription & Billing (" + user.getUsername() + ")");
            io.println("1. View Current Subscription Status");
            io.println("2. View Available Plans");
            io.println("3. Subscribe / Change Plan");
            io.println("4. Renew Current Plan");
            io.println("5. Toggle Auto-Renewal");
            io.println("6. Cancel Subscription");
            io.println("7. View Payment History");
            io.println("0. Back");

            int choice = io.readIntInRange("Select an option: ", 0, 7);
            try {
                switch (choice) {
                    case 1 -> showStatus(user.getId());
                    case 2 -> io.printPlansTable(subscriptionService.getAllPlans());
                    case 3 -> subscribeOrChange(user.getId());
                    case 4 -> renew(user.getId());
                    case 5 -> toggleAutoRenew(user.getId());
                    case 6 -> cancel(user.getId());
                    case 7 -> showPayments(user.getId());
                    case 0 -> {
                        return;
                    }
                }
            } catch (WatchItException ex) {
                io.printError(ex.getMessage());
            }
        }
    }

    public void printStatusBanner(String userId) {
        SubscriptionService.SubscriptionStatusReport report = subscriptionService.checkStatus(userId);
        io.printf("Plan: %s | Status: %s | Quota Used: %d/%d%n",
                report.tier().getDisplayName(),
                report.active() ? "ACTIVE (expires " + report.expirationDate() + ")"
                        : (report.expired() ? "EXPIRED" : "NO ACTIVE PLAN"),
                report.moviesWatched(),
                report.plan().getMaxMoviesPerMonth());
        for (String notice : report.notifications()) {
            io.printWarning(notice);
        }
    }

    private void showStatus(String userId) {
        SubscriptionService.SubscriptionStatusReport report = subscriptionService.checkStatus(userId);
        io.printDivider();
        io.printf("%-20s: %s%n", "Current Plan", report.tier().getDisplayName());
        io.printf("%-20s: $%.2f / month%n", "Monthly Price", report.plan().getMonthlyPrice());
        io.printf("%-20s: %s%n", "Resolution", report.plan().getResolution());
        io.printf("%-20s: %d device(s)%n", "Device Access", report.plan().getDeviceAccess());
        io.printf("%-20s: %d member(s)%n", "Family Sharing", report.plan().getFamilySharing());
        io.printf("%-20s: %s%n", "Benefits", report.plan().getAdditionalBenefit());
        io.printf("%-20s: %s%n", "Active", report.active() ? "Yes" : "No");
        if (report.startDate() != null) {
            io.printf("%-20s: %s%n", "Start Date", report.startDate());
            io.printf("%-20s: %s (%d day(s) remaining)%n", "Expiration Date", report.expirationDate(), report.daysRemaining());
            io.printf("%-20s: %s%n", "Auto-Renew", report.autoRenew() ? "Enabled" : "Disabled");
        }
        io.printf("%-20s: %d / %d (%d left)%n", "Monthly Usage",
                report.moviesWatched(), report.plan().getMaxMoviesPerMonth(), report.moviesRemaining());
        io.printDivider();
        for (String notice : report.notifications()) {
            io.printWarning(notice);
        }
    }

    private void subscribeOrChange(String userId) {
        io.printPlansTable(subscriptionService.getAllPlans());
        String rawPlan = io.readNonBlank("Enter desired plan (BASIC, STANDARD, PREMIUM): ");
        PlanTier targetTier = PlanTier.fromString(rawPlan).orElse(null);
        if (targetTier == null || !targetTier.isPaidPlan()) {
            io.printError("Please choose BASIC, STANDARD, or PREMIUM.");
            return;
        }

        boolean autoRenew = io.readYesNo("Enable automatic monthly renewal? (y/n): ");
        PaymentCard card = promptCardDetails();

        SubscriptionService.SubscriptionChangeResult result =
                subscriptionService.subscribeOrChangePlan(userId, targetTier, card, autoRenew);
        io.printSuccess("Subscribed to " + result.plan().getTier().getDisplayName()
                + " ($" + String.format("%.2f", result.receipt().amount()) + ").");
        io.println("Receipt ID: " + result.receipt().id() + " | Card: " + result.receipt().maskedCardNumber());
    }

    private void renew(String userId) {
        PaymentCard card = promptCardDetails();
        SubscriptionService.SubscriptionChangeResult result = subscriptionService.renewSubscription(userId, card);
        io.printSuccess("Renewed " + result.plan().getTier().getDisplayName()
                + " plan until " + result.user().getSubscription().getExpirationDate() + ".");
        io.println("Receipt ID: " + result.receipt().id() + " | Card: " + result.receipt().maskedCardNumber());
    }

    private void toggleAutoRenew(String userId) {
        boolean enable = io.readYesNo("Enable auto-renewal? (y/n): ");
        subscriptionService.toggleAutoRenew(userId, enable);
        io.printSuccess("Auto-renewal " + (enable ? "enabled." : "disabled."));
    }

    private void cancel(String userId) {
        if (!io.readYesNo("Are you sure you want to cancel your subscription? (y/n): ")) {
            io.println("Cancellation aborted.");
            return;
        }
        subscriptionService.cancelSubscription(userId);
        io.printSuccess("Subscription cancelled. Your account has been moved to Non-plan.");
    }

    private void showPayments(String userId) {
        List<PaymentTransaction> history = paymentService.getTransactionsForUser(userId);
        if (history.isEmpty()) {
            io.println("No payment transactions found.");
            return;
        }
        io.printDivider();
        io.printf("%-14s %-10s %-10s %-10s %-22s %-20s%n",
                "Receipt ID", "Plan", "Amount", "Status", "Card", "Date");
        io.printDivider();
        for (PaymentTransaction tx : history) {
            io.printf("%-14s %-10s $%-9.2f %-10s %-22s %-20s%n",
                    tx.id(),
                    tx.planTier().getDisplayName(),
                    tx.amount(),
                    tx.status(),
                    tx.maskedCardNumber(),
                    tx.processedAt().toLocalDate());
        }
        io.printDivider();
    }

    private PaymentCard promptCardDetails() {
        io.println("--- Card Payment Details (Visa / Mastercard) ---");
        String cardNumber = io.readNonBlank("16-digit Card Number: ");
        String holder = io.readNonBlank("Cardholder Name: ");
        String cvv = io.readNonBlank("3-digit CVV: ");
        YearMonth expiry = io.readCardExpiry("Expiry (MM/yy or yyyy-MM): ");
        return new PaymentCard(cardNumber, holder, cvv, expiry);
    }
}
