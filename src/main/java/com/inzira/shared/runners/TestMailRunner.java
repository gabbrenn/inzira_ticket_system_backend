package com.inzira.shared.runners;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.inzira.shared.entities.User;
import com.inzira.shared.services.EmailService;

/**
 * Sends a single test email on startup when app.mail.test.send-on-startup=true.
 * Useful for verifying SMTP configuration without wiring any UI.
 */
@Component
@ConditionalOnProperty(prefix = "app.mail.test", name = "send-on-startup", havingValue = "true")
public class TestMailRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(TestMailRunner.class);

    private final EmailService emailService;
    private final String to;
    private final String type;
    private final String firstName;
    private final String subject;
    private final String body;
    private final String frontendBaseUrl;

    public TestMailRunner(EmailService emailService,
                          @Value("${app.mail.test.to:}") String to,
                          @Value("${app.mail.test.type:notification}") String type,
                          @Value("${app.mail.test.first-name:Friend}") String firstName,
                          @Value("${app.mail.test.subject:Test Email}") String subject,
                          @Value("${app.mail.test.body:Hello from Inzira test runner.}") String body,
                          @Value("${app.frontend.base-url:http://localhost:5173}") String frontendBaseUrl) {
        this.emailService = emailService;
        this.to = to;
        this.type = type;
        this.firstName = firstName;
        this.subject = subject;
        this.body = body;
        this.frontendBaseUrl = frontendBaseUrl.endsWith("/") ? frontendBaseUrl.substring(0, frontendBaseUrl.length()-1) : frontendBaseUrl;
    }

    @Override
    public void run(String... args) {
        if (to == null || to.isBlank()) {
            log.warn("TestMailRunner enabled but no recipient configured. Set app.mail.test.to");
            return;
        }
        User u = new User();
        u.setEmail(to);
        u.setFirstName(firstName);
        try {
            switch (type.toLowerCase()) {
                case "reset", "password-reset" -> {
                    String link = frontendBaseUrl + "/reset-password?token=test-" + System.currentTimeMillis();
                    emailService.sendPasswordResetEmail(u, link);
                    log.info("TestMailRunner: requested password reset email to {}", to);
                }
                default -> {
                    emailService.sendUserNotification(u, subject, body);
                    log.info("TestMailRunner: requested notification email to {} with subject '{}'", to, subject);
                }
            }
        } catch (Exception ex) {
            log.error("TestMailRunner: failed to request email: {}", ex.getMessage(), ex);
        }
    }
}
