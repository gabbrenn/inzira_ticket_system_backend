package com.inzira.shared.events;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.inzira.shared.entities.BookingEvent;
import com.inzira.shared.entities.BookingEventType;
import com.inzira.shared.repositories.BookingEventRepository;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Counter;
import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class BookingEventsPublisher {

    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    private final Counter expiredCounter;
    private final Counter confirmedCounter;
    private final Counter failedCounter;

    @Autowired(required = false)
    private BookingEventRepository bookingEventRepository; // optional until JPA context initialized

    public BookingEventsPublisher(MeterRegistry registry) {
        this.expiredCounter = Counter.builder("booking.events.expired")
                .description("Number of expired booking events emitted")
                .register(registry);
        this.confirmedCounter = Counter.builder("booking.events.confirmed")
                .description("Number of confirmed booking events emitted")
                .register(registry);
        this.failedCounter = Counter.builder("booking.events.payment_failed")
                .description("Number of payment failed events emitted")
                .register(registry);
        registry.gauge("booking.events.active_emitters", emitters, List::size);
    }

    public SseEmitter register() {
        SseEmitter emitter = new SseEmitter(0L); // no timeout, rely on client
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(e -> emitters.remove(emitter));
        return emitter;
    }

    private void persist(Long bookingId, BookingEventType type, String details) {
        if (bookingEventRepository == null || bookingId == null)
            return;
        try {
            BookingEvent ev = new BookingEvent();
            com.inzira.shared.entities.Booking b = new com.inzira.shared.entities.Booking();
            b.setId(bookingId); // reference without hitting DB (JPA will use FK value)
            ev.setBooking(b);
            ev.setEventType(type);
            ev.setDetails(details);
            bookingEventRepository.save(ev);
        } catch (Exception e) {
            log.warn("Failed persisting booking event {} for booking {}: {}", type, bookingId, e.getMessage());
        }
    }

    public void bookingExpired(Long bookingId) {
        send("BOOKING_EXPIRED", "{\"bookingId\":" + bookingId + ",\"type\":\"BOOKING_EXPIRED\"}");
        persist(bookingId, BookingEventType.BOOKING_EXPIRED, null);
        expiredCounter.increment();
    }

    public void bookingConfirmed(Long bookingId) {
        send("BOOKING_CONFIRMED", "{\"bookingId\":" + bookingId + ",\"type\":\"BOOKING_CONFIRMED\"}");
        persist(bookingId, BookingEventType.BOOKING_CONFIRMED, null);
        confirmedCounter.increment();
    }

    public void paymentFailed(Long bookingId) {
        send("PAYMENT_FAILED", "{\"bookingId\":" + bookingId + ",\"type\":\"PAYMENT_FAILED\"}");
        persist(bookingId, BookingEventType.PAYMENT_FAILED, null);
        failedCounter.increment();
    }

    public void heartbeat() {
        long now = System.currentTimeMillis();
        send("HEARTBEAT", "{\"ts\":" + now + ",\"type\":\"HEARTBEAT\"}");
    }

    private void send(String event, String json) {
        emitters.forEach(emitter -> {
            try {
                emitter.send(SseEmitter.event().name(event).data(json));
            } catch (IOException e) {
                log.debug("Removing dead SSE emitter: {}", e.getMessage());
                emitter.complete();
                emitters.remove(emitter);
            }
        });
    }
}
