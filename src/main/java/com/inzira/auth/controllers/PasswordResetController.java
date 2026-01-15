package com.inzira.auth.controllers;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import com.inzira.auth.services.PasswordResetService;
import com.inzira.auth.repositories.PasswordResetTokenRepository;
import com.inzira.shared.repositories.UserRepository;
import com.inzira.shared.entities.User;
import com.inzira.auth.entities.PasswordResetToken;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/auth/password")
public class PasswordResetController {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetController.class);

    private final UserRepository userRepository;
    private final PasswordResetService passwordResetService;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;

    public PasswordResetController(UserRepository userRepository,
                                   PasswordResetService passwordResetService,
                                   PasswordResetTokenRepository tokenRepository,
                                   PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordResetService = passwordResetService;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // DTOs
    public record InitiateRequest(@Email @NotBlank String email) {}
    public record CompleteRequest(@NotBlank String token, @NotBlank String newPassword) {}

    @PostMapping("/reset-request")
    public ResponseEntity<?> initiate(@Valid @RequestBody InitiateRequest req) {
        userRepository.findByEmail(req.email())
            .ifPresentOrElse(passwordResetService::initiatePasswordReset,
                () -> log.debug("Password reset requested for unknown email {} (ignored)", req.email()));
        // Always return success to avoid email enumeration
        return ResponseEntity.ok(Map.of("message", "If the email exists, a reset link has been sent."));
    }

    @GetMapping("/validate")
    public ResponseEntity<?> validate(@RequestParam("token") String token) {
        boolean valid = passwordResetService.validateToken(token);
        return valid ? ResponseEntity.ok(Map.of("valid", true)) : ResponseEntity.badRequest().body(Map.of("valid", false, "error", "Invalid or expired token"));
    }

    @PostMapping("/reset")
    @Transactional
    public ResponseEntity<?> complete(@Valid @RequestBody CompleteRequest req) {
        // Fetch token entity directly to obtain userId so we can validate & consume atomically
        PasswordResetToken prt = tokenRepository.findByToken(req.token()).orElse(null);
        if (prt == null || prt.isUsed() || prt.getExpiresAt().isBefore(LocalDateTime.now())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid or expired token"));
        }
        User user = userRepository.findById(prt.getUserId()).orElse(null);
        if (user == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "User not found"));
        }
        // Update password
        user.setPassword(passwordEncoder.encode(req.newPassword()));
        // Mark token used
        prt.setUsed(true);
        tokenRepository.save(prt);
        userRepository.save(user);
        log.info("Password reset completed for user {}", user.getEmail());
        return ResponseEntity.ok(Map.of("message", "Password reset successful"));
    }
}
