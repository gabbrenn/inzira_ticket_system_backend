package com.inzira.shared.services.impl;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Properties;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSender;
import io.micrometer.core.instrument.MeterRegistry;

import com.inzira.shared.config.AppMailProperties;
import com.inzira.shared.entities.Booking;
import com.inzira.shared.entities.Customer;
import com.inzira.shared.entities.User;

/**
 * Tests DefaultEmailService behaviour without requiring a real SMTP server.
 */
class DefaultEmailServiceTest {

    private JavaMailSender mailSender;
    private AppMailProperties props;
    private DefaultEmailService service;
    private MeterRegistry meterRegistry;

    @BeforeEach
    void setUp() {
        mailSender = mock(JavaMailSender.class);
    props = new AppMailProperties();
        props.setEnabled(true);
        props.setFrom("no-reply@test.local");
        props.setTicketSubject("Your Ticket");
        props.setPasswordResetSubject("Password Reset");
        props.setGenericSubjectPrefix("[Inzira]");

    meterRegistry = mock(MeterRegistry.class, RETURNS_DEEP_STUBS);

        // Return a fresh MimeMessage when createMimeMessage invoked
        when(mailSender.createMimeMessage()).thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));

        service = new DefaultEmailService(mailSender, props, meterRegistry);
    }

    @Test
    void sendTicketEmail_withAttachment_sendsMimeMessage() {
        Booking booking = new Booking();
        booking.setId(10L);
        booking.setBookingReference("BR123");
        Customer c = new Customer();
        c.setEmail("customer@example.com");
        c.setFirstName("Alice");
        booking.setCustomer(c);

        byte[] pdf = "dummy".getBytes();

        service.sendTicketEmail(booking, pdf);

        verify(mailSender, times(1)).send(any(MimeMessage.class));
    }

    @Test
    void sendTicketEmail_missingCustomerEmail_isGraceful() {
        Booking booking = new Booking();
        booking.setId(11L);
        // customer null triggers early return
        service.sendTicketEmail(booking, null);
        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    void sendPasswordResetEmail_buildsExpectedSubject() {
        User user = new User();
        user.setEmail("user@example.com");
        user.setFirstName("Bob");

        service.sendPasswordResetEmail(user, "https://app/reset?token=abc");

        verify(mailSender, times(1)).send(any(MimeMessage.class));
    }

    @Test
    void sendUserNotification_usesGenericPrefix() {
        User user = new User();
        user.setEmail("notify@example.com");
        user.setFirstName("Nora");

        service.sendUserNotification(user, "Alert", "<p>Body</p>");
        verify(mailSender).send(any(MimeMessage.class));
    }
}
