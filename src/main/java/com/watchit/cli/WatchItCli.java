package com.watchit.cli;

import com.watchit.domain.model.Account;
import com.watchit.domain.model.Admin;
import com.watchit.domain.model.User;
import com.watchit.exception.WatchItException;
import com.watchit.service.AuthService;

import java.util.Objects;

/**
 * Top-level interactive CLI router managing authentication and session dispatching.
 */
public final class WatchItCli {
    private final ConsoleIO io;
    private final AuthService authService;
    private final UserMenuController userMenuController;
    private final AdminMenuController adminMenuController;

    public WatchItCli(
            ConsoleIO io,
            AuthService authService,
            UserMenuController userMenuController,
            AdminMenuController adminMenuController
    ) {
        this.io = Objects.requireNonNull(io);
        this.authService = Objects.requireNonNull(authService);
        this.userMenuController = Objects.requireNonNull(userMenuController);
        this.adminMenuController = Objects.requireNonNull(adminMenuController);
    }

    public void run() {
        try {
            while (true) {
                io.printHeader("Welcome to WatchIt Streaming Platform");
                io.println("1. Sign Up");
                io.println("2. Log In");
                io.println("0. Exit");

                int choice = io.readIntInRange("Select an option: ", 0, 2);
                try {
                    switch (choice) {
                        case 1 -> handleSignUp();
                        case 2 -> handleLogin();
                        case 0 -> {
                            io.println("Goodbye!");
                            return;
                        }
                    }
                } catch (WatchItException ex) {
                    io.printError(ex.getMessage());
                }
            }
        } catch (ConsoleIO.EndOfInputException e) {
            io.println("\nInput stream closed. Exiting WatchIt.");
        }
    }

    private void handleSignUp() {
        io.printHeader("Create a WatchIt Account");
        String firstName = io.readNonBlank("First name: ");
        String lastName = io.readNonBlank("Last name: ");
        String username = io.readNonBlank("Username (3-32 chars, no spaces): ");
        String email = io.readNonBlank("Email (@watchit.com for User, @watchit.admin.com for Admin): ");
        String password = io.readNonBlank("Password (8+ chars, 1 uppercase, 1 special char): ");

        Account account = authService.signUp(firstName, lastName, username, password, email);
        io.printSuccess(account.getRole() + " account created! Your ID is: " + account.getId());
    }

    private void handleLogin() {
        io.printHeader("Log In");
        String identifier = io.readNonBlank("Username or Account ID: ");
        String password = io.readNonBlank("Password: ");

        Account account = authService.login(identifier, password);
        if (account instanceof User user) {
            userMenuController.showMenu(user);
        } else if (account instanceof Admin admin) {
            adminMenuController.showMenu(admin);
        }
    }
}
