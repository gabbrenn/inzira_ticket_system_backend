package com.inzira.shared.services;

import com.inzira.shared.entities.Booking;
import com.inzira.shared.entities.User; // adjusted to actual package

public interface EmailService {

    void sendTicketEmail(Booking booking, byte[] ticketPdfBytes);

    void sendPasswordResetEmail(User user, String resetLink);

    void sendUserNotification(User user, String subject, String body);
}
