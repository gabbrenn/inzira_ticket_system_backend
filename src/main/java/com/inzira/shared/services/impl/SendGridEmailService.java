package com.inzira.shared.services.impl;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;

import com.inzira.shared.entities.Booking;
import com.inzira.shared.entities.User;
import com.inzira.shared.config.AppMailProperties;
import com.inzira.shared.services.EmailService;

@Service
@ConditionalOnExpression("${app.mail.enabled:false} and '${app.mail.provider:}'=='sendgrid'")
public class SendGridEmailService implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(SendGridEmailService.class);
    private static final String API_URL = "https://api.sendgrid.com/v3/mail/send";

    private final AppMailProperties props;
    private final String apiKey;
    private final HttpClient http;

    public SendGridEmailService(AppMailProperties props,
                                @Value("${app.mail.sendgrid.api-key:${SENDGRID_API_KEY:}}") String apiKey) {
        this.props = props;
        this.apiKey = apiKey;
        this.http = HttpClient.newHttpClient();
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("SendGrid API key is not configured. Set SENDGRID_API_KEY or app.mail.sendgrid.api-key.");
        }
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
        String attachmentsJson = "";
        if (ticketPdfBytes != null && ticketPdfBytes.length > 0) {
            String b64 = Base64.getEncoder().encodeToString(ticketPdfBytes);
            String filename = "ticket-" + safe(booking.getBookingReference()) + ".pdf";
            attachmentsJson = ",\"attachments\":[{\"content\":\"" + b64 + "\",\"type\":\"application/pdf\",\"filename\":\"" + filename + "\"}]";
        }
        String json = baseEmailJson(booking.getCustomer().getEmail(), subject, body, attachmentsJson);
        post(json, "ticket for booking " + booking.getId());
    }

    @Override
    public void sendPasswordResetEmail(User user, String resetLink) {
        if (user == null || user.getEmail() == null) {
            log.warn("Cannot send password reset email - user or email missing");
            return;
        }
        String subject = subject(props.getPasswordResetSubject());
        String body = "Hello " + safe(user.getFirstName()) + ",<br/><br/>"
                + "You requested a password reset. Click the link below to set a new password:<br/>"
                + "<a href='" + resetLink + "'>Reset Password</a><br/><br/>"
                + "If you did not request this, you can ignore this email.";
        String json = baseEmailJson(user.getEmail(), subject, body, "");
        post(json, "password reset for " + user.getEmail());
    }

    @Override
    public void sendUserNotification(User user, String subject, String body) {
        if (user == null || user.getEmail() == null) {
            log.warn("Cannot send notification email - user or email missing");
            return;
        }
        String json = baseEmailJson(user.getEmail(), subject(subject), body, "");
        post(json, "notification to " + user.getEmail());
    }

    private String baseEmailJson(String to, String subject, String htmlBody, String attachmentsJson) {
        String from = props.getFrom();
        StringBuilder sb = new StringBuilder();
        sb.append("{");
        sb.append("\"personalizations\":[{\"to\":[{\"email\":\"").append(escapeJson(to)).append("\"}]}],");
        sb.append("\"from\":{\"email\":\"").append(escapeJson(from)).append("\"},");
        sb.append("\"subject\":\"").append(escapeJson(subject)).append("\",");
        sb.append("\"content\":[{\"type\":\"text/html\",\"value\":\"")
          .append(escapeJson(htmlBody)).append("\"}]");
        if (!attachmentsJson.isBlank()) sb.append(attachmentsJson);
        sb.append("}");
        return sb.toString();
    }

    private void post(String json, String context) {
        if (apiKey == null || apiKey.isBlank()) {
            log.error("Cannot send email via SendGrid: API key missing. Context: {}", context);
            return;
        }
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(API_URL))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                log.info("SendGrid email sent: {} (status {})", context, resp.statusCode());
            } else {
                log.error("SendGrid email failed (status {}): {}", resp.statusCode(), resp.body());
            }
        } catch (Exception e) {
            log.error("SendGrid email exception for {}: {}", context, e.getMessage(), e);
        }
    }

    private String subject(String core) {
        String prefix = props.getGenericSubjectPrefix();
        if (prefix == null || prefix.isBlank()) return core;
        return prefix + " " + core;
    }

    private String safe(String v) { return v == null ? "" : v; }
    private String escapeJson(String v) { return v == null ? "" : v.replace("\\", "\\\\").replace("\"", "\\\""); }
}
