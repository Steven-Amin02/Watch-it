package com.watchit.service;

import com.watchit.domain.model.Account;
import com.watchit.domain.model.Admin;
import com.watchit.domain.model.User;
import com.watchit.domain.validation.Validators;
import com.watchit.exception.AuthenticationException;
import com.watchit.exception.DuplicateResourceException;
import com.watchit.exception.ResourceNotFoundException;
import com.watchit.exception.ValidationException;
import com.watchit.repository.AdminRepository;
import com.watchit.repository.UserRepository;
import com.watchit.security.PasswordHasher;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Handles account registration, authentication, and profile management.
 */
public final class AuthService {
    private final UserRepository userRepository;
    private final AdminRepository adminRepository;
    private final PasswordHasher passwordHasher;
    private final IdGenerator idGenerator;

    public AuthService(
            UserRepository userRepository,
            AdminRepository adminRepository,
            PasswordHasher passwordHasher,
            IdGenerator idGenerator
    ) {
        this.userRepository = Objects.requireNonNull(userRepository);
        this.adminRepository = Objects.requireNonNull(adminRepository);
        this.passwordHasher = Objects.requireNonNull(passwordHasher);
        this.idGenerator = Objects.requireNonNull(idGenerator);
    }

    public Account signUp(String firstName, String lastName, String username, String rawPassword, String email) {
        String validFirst = Validators.validatePersonName(firstName, "First name");
        String validLast = Validators.validatePersonName(lastName, "Last name");
        String validUsername = Validators.validateUsername(username);
        Validators.validateRawPassword(rawPassword);
        String cleanEmail = Validators.requireNonBlank(email, "Email").toLowerCase();

        ensureUsernameAvailable(validUsername, null);
        ensureEmailAvailable(cleanEmail, null);

        String hash = passwordHasher.hash(rawPassword);

        if (Validators.isAdminEmail(cleanEmail)) {
            String id = idGenerator.nextId("A", adminRepository::existsById);
            Admin admin = new Admin(id, validUsername, hash, cleanEmail, validFirst, validLast);
            return adminRepository.save(admin);
        } else if (Validators.isUserEmail(cleanEmail)) {
            String id = idGenerator.nextId("U", userRepository::existsById);
            User user = new User(id, validUsername, hash, cleanEmail, validFirst, validLast);
            return userRepository.save(user);
        } else {
            throw new ValidationException("Email must end with '@watchit.com' (User) or '@watchit.admin.com' (Admin).");
        }
    }

    /**
     * Authenticates a User or Admin by username or account ID and password.
     */
    public Account login(String usernameOrId, String rawPassword) {
        String identifier = Validators.requireNonBlank(usernameOrId, "Username or ID");
        if (rawPassword == null || rawPassword.isEmpty()) {
            throw new AuthenticationException("Invalid credentials.");
        }

        Optional<Account> matched = findAccount(identifier);
        if (matched.isEmpty() || !passwordHasher.verify(rawPassword, matched.get().getPasswordHash())) {
            throw new AuthenticationException("Invalid username/ID or password.");
        }
        return matched.get();
    }

    public User updatePassword(String userId, String currentPassword, String newRawPassword) {
        User user = getUserById(userId);
        if (!passwordHasher.verify(currentPassword, user.getPasswordHash())) {
            throw new AuthenticationException("Current password is incorrect.");
        }
        Validators.validateRawPassword(newRawPassword);
        user.setPasswordHash(passwordHasher.hash(newRawPassword));
        return userRepository.save(user);
    }

    public User updateUsername(String userId, String newUsername) {
        User user = getUserById(userId);
        String validUsername = Validators.validateUsername(newUsername);
        ensureUsernameAvailable(validUsername, userId);
        user.setUsername(validUsername);
        return userRepository.save(user);
    }

    public User updateEmail(String userId, String newEmail) {
        User user = getUserById(userId);
        String validEmail = Validators.validateUserEmail(newEmail);
        ensureEmailAvailable(validEmail, userId);
        user.setEmail(validEmail);
        return userRepository.save(user);
    }

    public User adminUpdateUser(
            String userId,
            String newFirstName,
            String newLastName,
            String newUsername,
            String newEmail,
            String newRawPassword
    ) {
        User user = getUserById(userId);
        if (newFirstName != null && !newFirstName.isBlank()) {
            user.setFirstName(newFirstName);
        }
        if (newLastName != null && !newLastName.isBlank()) {
            user.setLastName(newLastName);
        }
        if (newUsername != null && !newUsername.isBlank()) {
            String validUsername = Validators.validateUsername(newUsername);
            ensureUsernameAvailable(validUsername, userId);
            user.setUsername(validUsername);
        }
        if (newEmail != null && !newEmail.isBlank()) {
            String validEmail = Validators.validateUserEmail(newEmail);
            ensureEmailAvailable(validEmail, userId);
            user.setEmail(validEmail);
        }
        if (newRawPassword != null && !newRawPassword.isBlank()) {
            Validators.validateRawPassword(newRawPassword);
            user.setPasswordHash(passwordHasher.hash(newRawPassword));
        }
        return userRepository.save(user);
    }

    public void deleteUser(String userIdOrUsername) {
        User user = findUserByIdOrUsername(userIdOrUsername)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userIdOrUsername));
        userRepository.deleteById(user.getId());
    }

    public User getUserById(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + userId));
    }

    public Optional<User> findUserByIdOrUsername(String query) {
        if (query == null || query.isBlank()) {
            return Optional.empty();
        }
        String trimmed = query.trim();
        return userRepository.findById(trimmed)
                .or(() -> userRepository.findByUsername(trimmed));
    }

    public List<User> listAllUsers() {
        return userRepository.findAll();
    }

    public boolean isUsernameTaken(String username) {
        return userRepository.existsByUsername(username) || adminRepository.existsByUsername(username);
    }

    private Optional<Account> findAccount(String identifier) {
        Optional<User> user = userRepository.findById(identifier)
                .or(() -> userRepository.findByUsername(identifier));
        if (user.isPresent()) {
            return Optional.of(user.get());
        }
        Optional<Admin> admin = adminRepository.findById(identifier)
                .or(() -> adminRepository.findByUsername(identifier));
        return admin.map(a -> a);
    }

    private void ensureUsernameAvailable(String username, String excludeAccountId) {
        userRepository.findByUsername(username)
                .filter(u -> !u.getId().equals(excludeAccountId))
                .ifPresent(u -> {
                    throw new DuplicateResourceException("Username is already taken: " + username);
                });
        adminRepository.findByUsername(username)
                .filter(a -> !a.getId().equals(excludeAccountId))
                .ifPresent(a -> {
                    throw new DuplicateResourceException("Username is already taken: " + username);
                });
    }

    private void ensureEmailAvailable(String email, String excludeAccountId) {
        userRepository.findByEmail(email)
                .filter(u -> !u.getId().equals(excludeAccountId))
                .ifPresent(u -> {
                    throw new DuplicateResourceException("Email is already registered: " + email);
                });
        adminRepository.findByEmail(email)
                .filter(a -> !a.getId().equals(excludeAccountId))
                .ifPresent(a -> {
                    throw new DuplicateResourceException("Email is already registered: " + email);
                });
    }
}
