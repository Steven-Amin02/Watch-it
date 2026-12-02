package com.watchit.service;

import com.watchit.config.AppConfig;
import com.watchit.config.ApplicationContext;
import com.watchit.domain.model.Admin;
import com.watchit.domain.model.PaymentCard;
import com.watchit.domain.model.PaymentStatus;
import com.watchit.domain.model.PaymentTransaction;
import com.watchit.domain.model.Plan;
import com.watchit.domain.model.PlanTier;
import com.watchit.domain.model.User;
import com.watchit.exception.AuthorizationException;
import com.watchit.exception.PaymentException;
import com.watchit.exception.SubscriptionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SubscriptionAndPaymentServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void subscribeProcessesValidCardMasksReceiptAndRejectsInvalidCardAtomically() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-01T10:00:00Z"), ZoneOffset.UTC);
        ApplicationContext ctx = new ApplicationContext(new AppConfig(tempDir), clock);
        ctx.initialize();

        User user = (User) ctx.getAuthService().signUp("Liam", "Neeson", "liam", "Pass@1234", "liam@watchit.com");
        assertEquals(PlanTier.NONE, user.getSubscription().getPlanTier());

        // Invalid CVV fails atomically without changing user's subscription
        PaymentCard badCvvCard = new PaymentCard("4532015112830366", "Liam Neeson", "99", YearMonth.of(2028, 12));
        assertThrows(PaymentException.class, () ->
                ctx.getSubscriptionService().subscribeOrChangePlan(user.getId(), PlanTier.BASIC, badCvvCard, true));
        assertEquals(PlanTier.NONE, ctx.getAuthService().getUserById(user.getId()).getSubscription().getPlanTier());

        // Valid Visa succeeds and persists masked receipt
        PaymentCard validVisa = new PaymentCard("4532-0151-1283-0366", "Liam Neeson", "123", YearMonth.of(2028, 12));
        SubscriptionService.SubscriptionChangeResult res =
                ctx.getSubscriptionService().subscribeOrChangePlan(user.getId(), PlanTier.BASIC, validVisa, true);

        assertEquals(PlanTier.BASIC, res.user().getSubscription().getPlanTier());
        assertEquals(LocalDate.of(2026, 7, 1), res.user().getSubscription().getExpirationDate());
        assertEquals("****-****-****-0366", res.receipt().maskedCardNumber());
        assertEquals(PaymentStatus.COMPLETED, res.receipt().status());

        // Duplicate same active tier rejected
        assertThrows(SubscriptionException.class, () ->
                ctx.getSubscriptionService().subscribeOrChangePlan(user.getId(), PlanTier.BASIC, validVisa, true));

        List<PaymentTransaction> txs = ctx.getPaymentService().getTransactionsForUser(user.getId());
        assertEquals(2, txs.size()); // 1 FAILED + 1 COMPLETED

        // Cancel returns to NONE
        ctx.getSubscriptionService().cancelSubscription(user.getId());
        assertEquals(PlanTier.NONE, ctx.getAuthService().getUserById(user.getId()).getSubscription().getPlanTier());
    }

    @Test
    void expirationWarningAndAdminOnlyPlanModificationAreEnforced() {
        // Subscribe on June 1 -> expires July 1
        Clock day1 = Clock.fixed(Instant.parse("2026-06-01T10:00:00Z"), ZoneOffset.UTC);
        ApplicationContext ctx1 = new ApplicationContext(new AppConfig(tempDir), day1);
        ctx1.initialize();

        User alex = ctx1.getAuthService().findUserByIdOrUsername("alex").orElseThrow();
        Admin admin = (Admin) ctx1.getAuthService().login("admin", "Admin@1234");

        // Regular user cannot modify global plans (RBAC fix!)
        SubscriptionService.PlanUpdateRequest priceChange =
                new SubscriptionService.PlanUpdateRequest(20, 24.99, null, null, null, null);
        assertThrows(AuthorizationException.class, () ->
                ctx1.getSubscriptionService().updatePlan(alex, PlanTier.STANDARD, priceChange));

        // Admin CAN update plans
        Plan updatedPlan = ctx1.getSubscriptionService().updatePlan(admin, PlanTier.STANDARD, priceChange);
        assertEquals(20, updatedPlan.getMaxMoviesPerMonth());
        assertEquals(24.99, updatedPlan.getMonthlyPrice(), 0.001);

        // Advance clock to June 29 (2 days before July 1 expiration) -> expiringSoon warning triggered
        Clock day29 = Clock.fixed(Instant.parse("2026-06-29T10:00:00Z"), ZoneOffset.UTC);
        ApplicationContext ctx2 = new ApplicationContext(new AppConfig(tempDir), day29);
        SubscriptionService.SubscriptionStatusReport report = ctx2.getSubscriptionService().checkStatus(alex.getId());
        assertTrue(report.active());
        assertTrue(report.expiringSoon());
        assertEquals(2, report.daysRemaining());
        assertTrue(report.notifications().stream().anyMatch(n -> n.contains("expire in 2 day")));
    }
}
