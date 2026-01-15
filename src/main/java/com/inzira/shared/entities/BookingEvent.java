package com.inzira.shared.entities;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

/**
 * Immutable audit trail of booking lifecycle & payment related realtime events.
 * HEARTBEAT events are intentionally excluded from persistence.
 */
@Entity
@Table(name = "booking_events", indexes = {
        @Index(name = "idx_booking_events_booking_id", columnList = "booking_id"),
        @Index(name = "idx_booking_events_type_created", columnList = "event_type, created_at")
})
@Getter
@Setter
@ToString
public class BookingEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id")
    private Booking booking;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 40)
    private BookingEventType eventType;

    @Column(name = "details", length = 1000)
    private String details; // optional JSON snippet / context

    @CreationTimestamp
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;
}
