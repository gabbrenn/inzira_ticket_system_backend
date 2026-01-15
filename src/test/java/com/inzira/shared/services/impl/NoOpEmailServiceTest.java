package com.inzira.shared.services.impl;

import org.junit.jupiter.api.Test;

import com.inzira.shared.entities.Booking;
import com.inzira.shared.entities.User;

/**
 * Ensures NoOpEmailService performs no sending logic (cannot easily assert logging without additional appenders).
 */
class NoOpEmailServiceTest {

    @Test
    void methods_doNotThrow() {
        NoOpEmailService svc = new NoOpEmailService();
        // Minimal objects
        Booking b = new Booking();
        User u = new User();
        // Should not throw
        svc.sendTicketEmail(b, null);
        svc.sendPasswordResetEmail(u, "http://reset");
        svc.sendUserNotification(u, "Subj", "Body");
    }
}
