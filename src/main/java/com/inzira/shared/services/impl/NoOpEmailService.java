package com.inzira.shared.services.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import com.inzira.shared.entities.Booking;
import com.inzira.shared.entities.User;
import com.inzira.shared.services.EmailService;

@Service
@ConditionalOnProperty(prefix = "app.mail", name = "enabled", havingValue = "false", matchIfMissing = true)
public class NoOpEmailService implements EmailService {
    private static final Logger log = LoggerFactory.getLogger(NoOpEmailService.class);

    @Override
    public void sendTicketEmail(Booking booking, byte[] ticketPdfBytes) {
        log.debug("Email disabled - skipping ticket email for booking {}", booking != null ? booking.getId() : null);
    }

    @Override
    public void sendPasswordResetEmail(User user, String resetLink) {
        log.debug("Email disabled - skipping password reset email for user {}", user != null ? user.getEmail() : null);
    }

    @Override
    public void sendUserNotification(User user, String subject, String body) {
        log.debug("Email disabled - skipping notification email for user {}", user != null ? user.getEmail() : null);
    }
}
