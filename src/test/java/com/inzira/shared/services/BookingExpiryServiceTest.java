package com.inzira.shared.services;

import com.inzira.shared.entities.Booking;
import com.inzira.shared.entities.Schedule;
import com.inzira.shared.repositories.BookingRepository;
import com.inzira.shared.repositories.ScheduleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class BookingExpiryServiceTest {

    private BookingRepository bookingRepository;
    private ScheduleRepository scheduleRepository;
    private BookingExpiryService service;
    private com.inzira.shared.events.BookingEventsPublisher eventsPublisher;

    @BeforeEach
    void setup() {
        bookingRepository = Mockito.mock(BookingRepository.class);
        scheduleRepository = Mockito.mock(ScheduleRepository.class);
    eventsPublisher = Mockito.mock(com.inzira.shared.events.BookingEventsPublisher.class);
    service = new BookingExpiryService(bookingRepository, scheduleRepository, eventsPublisher);
        // Force expiry minutes to 5 for deterministic behavior
        ReflectionTestUtils.setField(service, "expiryMinutes", 5);
    }

    @Test
    @DisplayName("Expired PENDING unpaid bookings are deleted and seats restored")
    void testExpireUnpaidBookings() {
        // Arrange: stale booking created 10 minutes ago
        Booking b = new Booking();
        b.setId(1L);
        b.setBookingReference("BKTEST");
        b.setStatus("PENDING");
        b.setPaymentStatus("PENDING");
        b.setNumberOfSeats(3);
        b.setCreatedAt(LocalDateTime.now().minusMinutes(10));
        Schedule s = new Schedule();
        s.setId(100L);
        s.setAvailableSeats(20);
        b.setSchedule(s);

        when(bookingRepository.findByStatusAndPaymentStatusAndCreatedAtBefore(eq("PENDING"), eq("PENDING"), any(LocalDateTime.class)))
                .thenReturn(List.of(b));
        when(scheduleRepository.save(any(Schedule.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        service.expireUnpaidBookings();

        // Assert
        // Seats restored
        assertEquals(23, s.getAvailableSeats());
        verify(scheduleRepository, times(1)).save(s);
    verify(bookingRepository, times(1)).delete(b);
    verify(eventsPublisher, times(1)).bookingExpired(1L);
    }

    @Test
    @DisplayName("No action when no stale bookings exist")
    void testNoStaleBookings() {
        when(bookingRepository.findByStatusAndPaymentStatusAndCreatedAtBefore(eq("PENDING"), eq("PENDING"), any(LocalDateTime.class)))
                .thenReturn(List.of());
        service.expireUnpaidBookings();
        verify(scheduleRepository, never()).save(any());
        verify(bookingRepository, never()).delete(any());
    }
}
