package com.inzira.shared.controllers;

import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.inzira.shared.entities.User;
import com.inzira.shared.services.EmailService;

/**
 * Simple test-only controller to send emails on demand.
 * This controller is only active when app.mail.test.enabled=true.
 */
@RestController
@RequestMapping("/api/test/mail")
@ConditionalOnProperty(prefix = "app.mail.test", name = "enabled", havingValue = "true")
public class TestEmailController {

    private static final Logger log = LoggerFactory.getLogger(TestEmailController.class);

    private final EmailService emailService;
    private final String frontendBaseUrl;

    public TestEmailController(EmailService emailService,
                               @Value("${app.frontend.base-url:http://localhost:5173}") String frontendBaseUrl) {
        this.emailService = emailService;
        this.frontendBaseUrl = frontendBaseUrl.endsWith("/") ? frontendBaseUrl.substring(0, frontendBaseUrl.length()-1) : frontendBaseUrl;
    }

    public record NotificationRequest(String to, String subject, String body) {}
    public record PasswordResetRequest(String to, String firstName) {}

    @PostMapping("/notification")
    public ResponseEntity<?> sendNotification(@RequestBody NotificationRequest req) {
        if (req == null || req.to() == null || req.to().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Recipient 'to' is required"));
        }
        String subject = (req.subject() == null || req.subject().isBlank()) ? "Test Email" : req.subject();
        String body = (req.body() == null || req.body().isBlank()) ? "Hello from Inzira test endpoint." : req.body();
        User u = new User();
        u.setEmail(req.to());
        u.setFirstName("Friend");
        emailService.sendUserNotification(u, subject, body);
        log.info("Test notification email requested to {}", req.to());
        return ResponseEntity.ok(Map.of("status", "queued", "to", req.to(), "subject", subject));
    }

    @PostMapping("/password-reset")
    public ResponseEntity<?> sendPasswordReset(@RequestBody PasswordResetRequest req) {
        if (req == null || req.to() == null || req.to().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Recipient 'to' is required"));
        }
        String token = UUID.randomUUID().toString();
        String link = frontendBaseUrl + "/reset-password?token=" + token;
        User u = new User();
        u.setEmail(req.to());
        u.setFirstName(req.firstName() == null ? "Friend" : req.firstName());
        emailService.sendPasswordResetEmail(u, link);
        log.info("Test password reset email requested to {} with token {}", req.to(), token);
        return ResponseEntity.ok(Map.of("status", "queued", "to", req.to(), "link", link));
    }
}
