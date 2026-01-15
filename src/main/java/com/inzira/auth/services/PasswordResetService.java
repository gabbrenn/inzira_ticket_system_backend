package com.inzira.auth.services;

import java.time.LocalDateTime;
import java.util.UUID;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inzira.shared.entities.User; // corrected package
import com.inzira.auth.entities.PasswordResetToken;
import com.inzira.auth.repositories.PasswordResetTokenRepository;
import com.inzira.shared.services.EmailService;
import com.inzira.shared.config.AppMailProperties;

@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);

    private final EmailService emailService;
    private final PasswordResetTokenRepository tokenRepository;
    private final String frontendBaseUrl;
    private final AppMailProperties mailProps;

    // Token validity duration
    private static final Duration TOKEN_TTL = Duration.ofMinutes(30);

    public PasswordResetService(EmailService emailService,
                                PasswordResetTokenRepository tokenRepository,
                                @Value("${app.frontend.base-url:http://localhost:5173}") String frontendBaseUrl,
                                AppMailProperties mailProps) {
        this.emailService = emailService;
        this.tokenRepository = tokenRepository;
        this.frontendBaseUrl = frontendBaseUrl.endsWith("/") ? frontendBaseUrl.substring(0, frontendBaseUrl.length()-1) : frontendBaseUrl;
        this.mailProps = mailProps;
    }

    @Transactional
    public void initiatePasswordReset(User user) {
        if (user == null || user.getEmail() == null) {
            log.warn("Cannot initiate password reset - user/email missing");
            return;
        }
        String token = UUID.randomUUID().toString();
        PasswordResetToken prt = new PasswordResetToken();
        prt.setToken(token);
        prt.setUserId(user.getId());
        prt.setExpiresAt(LocalDateTime.now().plus(TOKEN_TTL));
        tokenRepository.save(prt);
        String resetLink = frontendBaseUrl + "/reset-password?token=" + token;
        emailService.sendPasswordResetEmail(user, resetLink);
        // Always log token, and if email is disabled, also log the reset link to aid manual testing
        log.info("Initiated password reset for user {} token {}", user.getEmail(), token);
        if (mailProps != null && !mailProps.isEnabled()) {
            log.info("Email is disabled (app.mail.enabled=false). Use this link to reset password: {}", resetLink);
        }
    }

    @Transactional(readOnly = true)
    public boolean validateToken(String token) {
        return tokenRepository.findByToken(token)
            .filter(t -> !t.isUsed())
            .filter(t -> t.getExpiresAt().isAfter(LocalDateTime.now()))
            .isPresent();
    }

    @Transactional
    public boolean consumeToken(String token) {
        // Load the token entity and update its state directly so the persistence context
        // reflects the change (bulk update queries like markUsed can leave the managed
        // entity with a stale "used" flag causing a second consume to still succeed).
        return tokenRepository.findByToken(token)
                .filter(t -> !t.isUsed())
                .filter(t -> t.getExpiresAt().isAfter(LocalDateTime.now()))
                .map(t -> {
                    t.setUsed(true);
                    tokenRepository.save(t); // persist state change
                    return true;
                }).orElse(false);
    }

    @Transactional
    public int purgeExpiredTokens() {
        return tokenRepository.deleteExpired(LocalDateTime.now());
    }
}
