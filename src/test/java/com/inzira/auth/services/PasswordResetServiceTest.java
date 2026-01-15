package com.inzira.auth.services;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import com.inzira.auth.repositories.PasswordResetTokenRepository;
import com.inzira.shared.entities.User;
import com.inzira.auth.entities.PasswordResetToken;
import com.inzira.shared.services.EmailService;
import com.inzira.shared.config.AppMailProperties;

import org.mockito.Mockito;

@DataJpaTest
@Import({PasswordResetService.class})
@ActiveProfiles("test")
class PasswordResetServiceTest {

    @Autowired
    private PasswordResetTokenRepository tokenRepo;

    @Autowired
    private PasswordResetService passwordResetService;

    // Provide a mock EmailService bean via a static inner configuration if needed
    @org.springframework.boot.test.context.TestConfiguration
    static class Cfg {
        @org.springframework.context.annotation.Bean
        EmailService emailService() { return Mockito.mock(EmailService.class); }
        @org.springframework.context.annotation.Bean
        AppMailProperties appMailProperties() { return new AppMailProperties(); }
        @org.springframework.context.annotation.Bean
        PasswordResetService passwordResetService(EmailService emailService, PasswordResetTokenRepository repo, AppMailProperties appMailProperties) {
            // Ensure email is considered disabled in tests to exercise logging path without requiring SMTP
            appMailProperties.setEnabled(false);
            return new PasswordResetService(emailService, repo, "http://localhost:5173", appMailProperties);
        }
    }

    @Autowired
    private EmailService emailService; // injected mock

    private User buildUser() {
        User u = new User();
        u.setId(1L);
        u.setEmail("u@test");
        u.setFirstName("Test");
        return u;
    }

    @Test
    void initiateAndValidateAndConsumeFlow() {
        User user = buildUser();
        passwordResetService.initiatePasswordReset(user);
        PasswordResetToken token = tokenRepo.findAll().stream().findFirst().orElseThrow();
        assertThat(passwordResetService.validateToken(token.getToken())).isTrue();
        assertThat(passwordResetService.consumeToken(token.getToken())).isTrue();
        // second consume fails
        assertThat(passwordResetService.consumeToken(token.getToken())).isFalse();
    }

    @Test
    void initiateUsesFrontendBaseUrl() {
        User user = buildUser();
        passwordResetService.initiatePasswordReset(user);
        ArgumentCaptor<String> linkCap = ArgumentCaptor.forClass(String.class);
        // verify email service called with link containing base URL
    Mockito.verify(emailService, Mockito.atLeastOnce()).sendPasswordResetEmail(Mockito.eq(user), linkCap.capture());
        assertThat(linkCap.getValue()).startsWith("http://localhost:5173/reset-password?token=");
    }

    @Test
    void purgeExpiredRemovesOld() {
        PasswordResetToken t = new PasswordResetToken();
        t.setToken("expired");
        t.setUserId(2L);
        t.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        tokenRepo.save(t);
        int removed = passwordResetService.purgeExpiredTokens();
        assertThat(removed).isEqualTo(1);
    }

    @Test
    void validateTokenRejectsExpired() {
        PasswordResetToken t = new PasswordResetToken();
        t.setToken("exp2");
        t.setUserId(3L);
        t.setExpiresAt(LocalDateTime.now().minusMinutes(5));
        tokenRepo.save(t);
        assertThat(passwordResetService.validateToken("exp2")).isFalse();
    }
}
