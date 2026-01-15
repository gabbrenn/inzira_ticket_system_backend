package com.inzira.shared.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.inzira.shared.entities.BookingEvent;
import com.inzira.shared.entities.BookingEventType;

public interface BookingEventRepository extends JpaRepository<BookingEvent, Long> {
    List<BookingEvent> findByBookingIdOrderByCreatedAtAsc(Long bookingId);
    long countByEventType(BookingEventType type);
}
