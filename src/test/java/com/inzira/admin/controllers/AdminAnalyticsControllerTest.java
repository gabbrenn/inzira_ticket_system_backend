package com.inzira.admin.controllers;

import com.inzira.shared.exceptions.ApiResponse;
import com.inzira.shared.repositories.BookingRepository;
import com.inzira.shared.repositories.PaymentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/**
 * Focused unit tests on aggregation logic inside AdminAnalyticsController.
 * We mock repositories so no DB is required.
 */
public class AdminAnalyticsControllerTest {

    private final BookingRepository bookingRepository = Mockito.mock(BookingRepository.class);
    private final PaymentRepository paymentRepository = Mockito.mock(PaymentRepository.class);
    private final AdminAnalyticsController controller = new AdminAnalyticsController(bookingRepository, paymentRepository);

    @Test
    @DisplayName("Daily bookings trend computes inclusive date range buckets")
    void testBookingsByDay() {
        LocalDate start = LocalDate.now().minusDays(2);
        LocalDate end = LocalDate.now();

        // Simulate counts for each day
        when(bookingRepository.countByCreatedAtBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(5L, 3L, 0L); // sequential answers for 3 days

        ResponseEntity<ApiResponse<List<AdminAnalyticsController.TrendPoint>>> resp = controller.bookingsByDay(start, end);
        assertEquals(200, resp.getStatusCode().value());
        assertTrue(resp.getBody().isSuccess());
        List<AdminAnalyticsController.TrendPoint> points = resp.getBody().getData();
        assertEquals(3, points.size());
        assertEquals(5L, points.get(0).value);
        assertEquals(3L, points.get(1).value);
        assertEquals(0L, points.get(2).value);
    }

    @Test
    @DisplayName("Weekly payments trend aligns to Monday and sums amounts")
    void testPaymentsByWeek() {
        LocalDate start = LocalDate.of(2025, 1, 8); // Wednesday
        LocalDate end = start.plusDays(10); // spans into next week

        // For week segments we expect 2 repository calls
    when(paymentRepository.sumSuccessfulAmountBetween(any(LocalDateTime.class), any(LocalDateTime.class)))
        .thenReturn(java.math.BigDecimal.valueOf(150)) // first (partial) week total
        .thenReturn(java.math.BigDecimal.valueOf(25)); // second week total

        ResponseEntity<ApiResponse<List<AdminAnalyticsController.TrendPoint>>> resp = controller.paymentsByWeek(start, end);
        List<AdminAnalyticsController.TrendPoint> points = resp.getBody().getData();
        assertEquals(2, points.size());
        // First bucket sum 150, second 25
        assertEquals(150L, points.get(0).value);
        assertEquals(25L, points.get(1).value);
    }

    // No longer need individual payment mocks since repository now aggregates sums directly.
}
