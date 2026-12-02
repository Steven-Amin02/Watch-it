package com.watchit.service;

import com.watchit.domain.model.Account;
import com.watchit.domain.model.AccountRole;
import com.watchit.domain.model.Admin;
import com.watchit.domain.model.User;
import com.watchit.exception.AuthenticationException;
import com.watchit.exception.DuplicateResourceException;
import com.watchit.exception.ValidationException;
import com.watchit.repository.json.JsonAdminRepository;
import com.watchit.repository.json.JsonUserRepository;
import com.watchit.security.Pbkdf2PasswordHasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {

    @TempDir
    Path tempDir;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                new JsonUserRepository(tempDir.resolve("users.json")),
                new JsonAdminRepository(tempDir.resolve("admins.json")),
                new Pbkdf2PasswordHasher(10_000),
                new IdGenerator()
        );
    }

    @Test
    void signUpCreatesUserAndAdminByEmailDomainAndAuthenticatesByUsernameOrId() {
        Account userAcc = authService.signUp("Sara", "Connor", "sara.c", "Strong@123", "sara@watchit.com");
        Account adminAcc = authService.signUp("Root", "Admin", "rootadmin", "Admin@999", "root@watchit.admin.com");

        assertInstanceOf(User.class, userAcc);
        assertEquals(AccountRole.USER, userAcc.getRole());
        assertTrue(userAcc.getId().startsWith("U-"));

        assertInstanceOf(Admin.class, adminAcc);
        assertEquals(AccountRole.ADMIN, adminAcc.getRole());
        assertTrue(adminAcc.getId().startsWith("A-"));

        assertEquals(userAcc.getId(), authService.login("sara.c", "Strong@123").getId());
        assertEquals(userAcc.getId(), authService.login(userAcc.getId(), "Strong@123").getId());
        assertEquals(adminAcc.getId(), authService.login("rootadmin", "Admin@999").getId());

        assertThrows(AuthenticationException.class, () -> authService.login("sara.c", "Wrong@123"));
    }

    @Test
    void signUpRejectsDuplicateUsernameWeakPasswordAndInvalidEmail() {
        authService.signUp("John", "Doe", "johndoe", "Pass@1234", "john@watchit.com");

        assertThrows(DuplicateResourceException.class, () ->
                authService.signUp("Jane", "Doe", "johndoe", "Pass@1234", "jane@watchit.com"));
        assertThrows(DuplicateResourceException.class, () ->
                authService.signUp("John", "Admin", "johndoe", "Pass@1234", "john@watchit.admin.com"));
        assertThrows(ValidationException.class, () ->
                authService.signUp("Bob", "Weak", "bobweak", "weakpass", "bob@watchit.com"));
        assertThrows(ValidationException.class, () ->
                authService.signUp("Bad", "Mail", "badmail", "Pass@1234", "bad@gmail.com"));
    }

    @Test
    void userCanUpdateCredentialsAndBeDeleted() {
        User user = (User) authService.signUp("Maya", "Lin", "mayalin", "Init@1234", "maya@watchit.com");

        authService.updateUsername(user.getId(), "maya_updated");
        authService.updateEmail(user.getId(), "maya.new@watchit.com");
        authService.updatePassword(user.getId(), "Init@1234", "Updated@567");

        assertThrows(AuthenticationException.class, () -> authService.login("maya_updated", "Init@1234"));
        assertEquals(user.getId(), authService.login("maya_updated", "Updated@567").getId());

        authService.deleteUser("maya_updated");
        assertTrue(authService.listAllUsers().isEmpty());
    }
}
