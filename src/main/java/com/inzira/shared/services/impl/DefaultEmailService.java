package com.inzira.shared.services.impl;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.core.io.InputStreamSource;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import com.inzira.shared.entities.Booking;
import com.inzira.shared.entities.User;
import com.inzira.shared.config.AppMailProperties;
import com.inzira.shared.services.EmailService;

@Service
@ConditionalOnExpression("${app.mail.enabled:false} and '${app.mail.provider:smtp}'=='smtp'")
public class DefaultEmailService implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(DefaultEmailService.class);

    private final JavaMailSender mailSender;
    private final AppMailProperties props;
    private final Counter ticketSuccess;
    private final Counter ticketFailure;
    private final Counter passwordResetSuccess;
    private final Counter passwordResetFailure;
    private final Counter notificationSuccess;
    private final Counter notificationFailure;

    public DefaultEmailService(JavaMailSender mailSender, AppMailProperties props, MeterRegistry meterRegistry) {
        this.mailSender = mailSender;
        this.props = props;
        this.ticketSuccess = Counter.builder("email.sent").tag("type","ticket").tag("outcome","success").description("Successful ticket emails").register(meterRegistry);
        this.ticketFailure = Counter.builder("email.sent").tag("type","ticket").tag("outcome","failure").description("Failed ticket emails").register(meterRegistry);
        this.passwordResetSuccess = Counter.builder("email.sent").tag("type","password_reset").tag("outcome","success").description("Successful password reset emails").register(meterRegistry);
        this.passwordResetFailure = Counter.builder("email.sent").tag("type","password_reset").tag("outcome","failure").description("Failed password reset emails").register(meterRegistry);
        this.notificationSuccess = Counter.builder("email.sent").tag("type","notification").tag("outcome","success").description("Successful notification emails").register(meterRegistry);
        this.notificationFailure = Counter.builder("email.sent").tag("type","notification").tag("outcome","failure").description("Failed notification emails").register(meterRegistry);
    }

    @Override
    public void sendTicketEmail(Booking booking, byte[] ticketPdfBytes) {
        if (booking == null || booking.getCustomer() == null || booking.getCustomer().getEmail() == null) {
            log.warn("Cannot send ticket email - booking or customer email missing");
            return;
        }
        String subject = subject(props.getTicketSubject());
        String body = "Dear " + safe(booking.getCustomer().getFirstName()) + ",<br/><br/>" +
                "Please find attached your ticket (Booking Ref: " + safe(booking.getBookingReference()) + ").<br/><br/>" +
                "Thank you for choosing Inzira.";
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, ticketPdfBytes != null, StandardCharsets.UTF_8.name());
            helper.setFrom(props.getFrom());
            helper.setTo(booking.getCustomer().getEmail());
            helper.setSubject(subject);
            helper.setText(body, true);
            if (ticketPdfBytes != null) {
                InputStreamSource source = () -> new ByteArrayInputStream(ticketPdfBytes);
                helper.addAttachment("ticket-" + booking.getBookingReference() + ".pdf", source);
            }
            mailSender.send(message);
            ticketSuccess.increment();
            log.info("Sent ticket email for booking {}", booking.getId());
        } catch (MessagingException | MailException e) {
            ticketFailure.increment();
            log.error("Failed to send ticket email for booking {}: {}", booking.getId(), e.getMessage(), e);
        }
    }

    @Override
    public void sendPasswordResetEmail(User user, String resetLink) {
        if (user == null || user.getEmail() == null) {
            log.warn("Cannot send password reset email - user or email missing");
            return;
        }
        String subject = subject(props.getPasswordResetSubject());
        String body = "Hello " + safe(user.getFirstName()) + ",<br/><br/>" +
                "You requested a password reset. Click the link below to set a new password:<br/>" +
                "<a href='" + resetLink + "'>Reset Password</a><br/><br/>" +
                "If you did not request this, you can ignore this email.";
        if (sendSimpleHtml(user.getEmail(), subject, body)) {
            passwordResetSuccess.increment();
        } else {
            passwordResetFailure.increment();
        }
    }

    @Override
    public void sendUserNotification(User user, String subject, String body) {
        if (user == null || user.getEmail() == null) {
            log.warn("Cannot send notification email - user or email missing");
            return;
        }
        if (sendSimpleHtml(user.getEmail(), subject(subject), body)) {
            notificationSuccess.increment();
        } else {
            notificationFailure.increment();
        }
    }
    private boolean sendSimpleHtml(String to, String subject, String html) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());
            helper.setFrom(props.getFrom());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(message);
            log.debug("Sent email to {} subject='{}'", to, subject);
            return true;
        } catch (MessagingException | MailException e) {
            log.error("Failed to send email to {}: {}", to, e.getMessage(), e);
            return false;
        }
    }

    private String subject(String core) {
        String prefix = props.getGenericSubjectPrefix();
        if (prefix == null || prefix.isBlank()) return core;
        return prefix + " " + core;
    }

    private String safe(String v) { return v == null ? "" : v; }
}
