package com.watchit.cli;

import com.watchit.domain.model.Account;
import com.watchit.domain.model.Admin;
import com.watchit.domain.model.User;
import com.watchit.domain.validation.Validators;
import com.watchit.exception.ValidationException;
import com.watchit.exception.WatchItException;
import com.watchit.service.AuthService;

import java.util.Objects;

/**
 * Top-level CLI welcome router with live-validated Sign-Up wizard,
 * auto-login onboarding, and smooth session dispatch.
 */
public final class WatchItCli {
    private final ConsoleIO io;
    private final AuthService authService;
    private final UserMenuController userMenuController;
    private final AdminMenuController adminMenuController;
    private final SubscriptionMenuController subscriptionMenuController;

    public WatchItCli(
            ConsoleIO io,
            AuthService authService,
            UserMenuController userMenuController,
            AdminMenuController adminMenuController,
            SubscriptionMenuController subscriptionMenuController
    ) {
        this.io = Objects.requireNonNull(io);
        this.authService = Objects.requireNonNull(authService);
        this.userMenuController = Objects.requireNonNull(userMenuController);
        this.adminMenuController = Objects.requireNonNull(adminMenuController);
        this.subscriptionMenuController = Objects.requireNonNull(subscriptionMenuController);
    }

    public void run() {
        try {
            while (true) {
                io.printBanner();
                io.println();
                io.printMenuOption("1", "Log In", "Sign in with username or account ID");
                io.printMenuOption("2", "Create Account", "Register a new User or Admin account");
                io.printMenuOption("0", "Exit", null);
                io.println();
                String sep = " " + io.symbols().dot() + " ";
                io.printInfo("Demo accounts (if seeded): alex / Watch@1234" + sep + "admin / Admin@1234");

                int choice = io.readIntInRange("\n  Choose option: ", 0, 2);
                try {
                    switch (choice) {
                        case 1 -> handleLogin();
                        case 2 -> handleSignUpWizard();
                        case 0 -> {
                            io.println();
                            io.printSuccess("Thanks for watching with WatchIt. Goodbye!");
                            return;
                        }
                    }
                } catch (ConsoleIO.FormCancelledException e) {
                    io.printInfo("Cancelled.");
                } catch (WatchItException ex) {
                    io.printError(ex.getMessage());
                }
            }
        } catch (ConsoleIO.EndOfInputException e) {
            io.println("\nInput stream closed. Exiting WatchIt.");
        }
    }

    private void handleLogin() {
        io.printScreenHeader("Log In", io.theme().dim("Type 'cancel' at any prompt to go back"));
        String identifier = io.readCancelableNonBlank("  Username or ID: ");
        String password = io.readCancelablePassword("  Password: ");

        Account account = authService.login(identifier, password);
        dispatchAccount(account);
    }

    /**
     * Step-by-step live-validated registration so mistyping one field never wipes prior input.
     */
    private void handleSignUpWizard() {
        io.printScreenHeader("Create Account", io.theme().dim("5 quick steps " + io.symbols().dot() + " type 'cancel' anytime to abort"));

        String firstName = promptValidated("  [1/5] First name: ",
                val -> Validators.validatePersonName(val, "First name"));

        String lastName = promptValidated("  [2/5] Last name: ",
                val -> Validators.validatePersonName(val, "Last name"));

        String username = promptValidated("  [3/5] Username (3-32 chars, no spaces): ", val -> {
            String valid = Validators.validateUsername(val);
            if (authService.isUsernameTaken(valid)) {
                throw new ValidationException("Username '" + valid + "' is already taken. Choose another.");
            }
            return valid;
        });

        String email = promptValidated("  [4/5] Email (@watchit.com for User, @watchit.admin.com for Admin): ", val -> {
            String trimmed = val.trim().toLowerCase();
            if (!Validators.isUserEmail(trimmed) && !Validators.isAdminEmail(trimmed)) {
                throw new ValidationException("Email must end with '@watchit.com' or '@watchit.admin.com'.");
            }
            return trimmed;
        });

        String password;
        while (true) {
            String raw = io.readCancelablePassword("  [5/5] Password (8+ chars, 1 uppercase, 1 special e.g. @#$*): ");
            try {
                Validators.validateRawPassword(raw);
                password = raw;
                break;
            } catch (ValidationException ex) {
                io.printError(ex.getMessage());
            }
        }

        Account created = authService.signUp(firstName, lastName, username, password, email);
        io.println();
        io.printSuccess("Welcome aboard, " + created.getFullName() + "! Account ID: " + created.getId());

        if (io.readYesNo("  Sign in right now as '" + created.getUsername() + "'?", true)) {
            if (created instanceof User newUser) {
                if (io.readYesNo("  Pick a subscription plan now to unlock streaming?", false)) {
                    try {
                        subscriptionMenuController.quickCheckoutFlow(newUser.getId());
                    } catch (ConsoleIO.FormCancelledException e) {
                        io.printInfo("Skipped plan selection " + io.symbols().dash() + " you can subscribe anytime from Home.");
                    } catch (WatchItException ex) {
                        io.printError(ex.getMessage());
                    }
                }
            }
            dispatchAccount(created);
        }
    }

    private void dispatchAccount(Account account) {
        if (account instanceof User user) {
            userMenuController.showMenu(user);
        } else if (account instanceof Admin admin) {
            adminMenuController.showMenu(admin);
        }
    }

    @FunctionalInterface
    private interface StringValidator {
        String validate(String input);
    }

    private String promptValidated(String prompt, StringValidator validator) {
        while (true) {
            String raw = io.readCancelableNonBlank(prompt);
            try {
                return validator.validate(raw);
            } catch (ValidationException ex) {
                io.printError(ex.getMessage());
            }
        }
    }
}
