package com.inzira.shared.services;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inzira.shared.entities.Booking;
import com.inzira.shared.entities.Schedule;
import com.inzira.shared.repositories.BookingRepository;
import com.inzira.shared.repositories.ScheduleRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Automatically removes seat holds (PENDING + PENDING payment) older than the configured window.
 * Default window: 5 minutes. Makes seats available to other customers.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BookingExpiryService {

    private final BookingRepository bookingRepository;
    private final ScheduleRepository scheduleRepository;
    private final com.inzira.shared.events.BookingEventsPublisher eventsPublisher;

    @Value("${booking.expiry.minutes:5}")
    private int expiryMinutes;

    // Runs every minute to promptly release seats
    @Scheduled(fixedRate = 60_000)
    @Transactional
    public void expireUnpaidBookings() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(expiryMinutes);

        // Use existing method (LocalDateTime version); OffsetDateTime overload kept for future if needed.
        List<Booking> stale = bookingRepository
                .findByStatusAndPaymentStatusAndCreatedAtBefore("PENDING", "PENDING", cutoff);

        if (stale.isEmpty()) {
            return; // Fast exit: nothing to do
        }

        log.info("Expiring {} stale pending bookings (cutoff {} minutes ago)", stale.size(), expiryMinutes);

        for (Booking b : stale) {
            try {
                Schedule schedule = b.getSchedule();
                // Restore seats
                schedule.setAvailableSeats(schedule.getAvailableSeats() + b.getNumberOfSeats());
                scheduleRepository.save(schedule);
                bookingRepository.delete(b); // Delete first to ensure persistence success
                // Emit SSE event
                eventsPublisher.bookingExpired(b.getId());
                log.debug("Expired booking {} and restored {} seat(s) on schedule {} (event sent)", b.getBookingReference(), b.getNumberOfSeats(), schedule.getId());
            } catch (Exception e) {
                log.error("Failed expiring booking id={} ref={} : {}", b.getId(), b.getBookingReference(), e.getMessage(), e);
            }
        }
    }
}