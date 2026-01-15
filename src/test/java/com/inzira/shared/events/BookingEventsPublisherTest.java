package com.inzira.shared.events;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.io.IOException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.inzira.shared.entities.BookingEvent;
import com.inzira.shared.entities.BookingEventType;
import com.inzira.shared.repositories.BookingEventRepository;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

/**
 * Focused unit tests for {@link BookingEventsPublisher} validating:
 *  - Event persistence (excluding heartbeat)
 *  - Metrics counters and active emitters gauge
 *  - Emitter removal on IO failure
 */
class BookingEventsPublisherTest {

    private MeterRegistry registry;
    private BookingEventRepository bookingEventRepository;
    private BookingEventsPublisher publisher;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
        bookingEventRepository = Mockito.mock(BookingEventRepository.class);
        when(bookingEventRepository.save(any(BookingEvent.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        publisher = new BookingEventsPublisher(registry);
        // Inject mock repo (field injection in component)
        ReflectionTestUtils.setField(publisher, "bookingEventRepository", bookingEventRepository);
    }

    @Test
    @DisplayName("bookingExpired persists event, increments counter, and sends through emitter")
    void bookingExpired_persistsEvent_andIncrementsCounter_andSends() {
        long bookingId = 42L;
        TestEmitter emitter = new TestEmitter();
        // Register then swap internal list to contain only our emitter
        publisher.register();
        @SuppressWarnings("unchecked")
        var emitters = (java.util.List<SseEmitter>) ReflectionTestUtils.getField(publisher, "emitters");
        emitters.clear();
        emitters.add(emitter);

        publisher.bookingExpired(bookingId);

        Double count = registry.find("booking.events.expired").counter().count();
        assertEquals(1.0d, count, 0.0001, "Expired counter should increment");

        ArgumentCaptor<BookingEvent> captor = ArgumentCaptor.forClass(BookingEvent.class);
        verify(bookingEventRepository, times(1)).save(captor.capture());
        BookingEvent saved = captor.getValue();
        assertEquals(BookingEventType.BOOKING_EXPIRED, saved.getEventType());
        assertNotNull(saved.getBooking());
        assertEquals(bookingId, saved.getBooking().getId());
        assertTrue(emitter.sent, "Emitter should have been used to send event");

        Double gaugeVal = registry.find("booking.events.active_emitters").gauge().value();
        assertEquals(1.0d, gaugeVal, 0.0001, "Active emitters gauge should reflect registered emitter");
    }

    @Test
    @DisplayName("Emitter throwing IOException is removed from active list")
    void emitterIOException_removesEmitter() {
        FailingEmitter failing = new FailingEmitter();
        @SuppressWarnings("unchecked")
        var emitters = (java.util.List<SseEmitter>) ReflectionTestUtils.getField(publisher, "emitters");
        emitters.clear();
        emitters.add(failing);

        publisher.bookingExpired(99L); // triggers send -> IOException -> removal

        Double gaugeVal = registry.find("booking.events.active_emitters").gauge().value();
        assertEquals(0.0d, gaugeVal, 0.0001, "Failing emitter should have been removed");
    }

    @Test
    @DisplayName("Heartbeat does not persist or increment event counters")
    void heartbeat_doesNotPersistOrIncrementCounters() {
        publisher.heartbeat();
        verify(bookingEventRepository, never()).save(any());
        // Counters are registered at publisher construction; ensure they remain at zero
        assertEquals(0.0d, registry.find("booking.events.expired").counter().count(), 0.0001, "Expired counter should remain zero");
        assertEquals(0.0d, registry.find("booking.events.confirmed").counter().count(), 0.0001, "Confirmed counter should remain zero");
        assertEquals(0.0d, registry.find("booking.events.payment_failed").counter().count(), 0.0001, "Failed counter should remain zero");
    }

    // --- Helper emitters --------------------------------------------------
    static class TestEmitter extends SseEmitter {
        boolean sent = false;
        TestEmitter() { super(0L); }
        @Override
        public void send(SseEventBuilder builder) throws IOException { sent = true; }
    }

    static class FailingEmitter extends SseEmitter {
        FailingEmitter() { super(0L); }
        @Override
        public void send(SseEventBuilder builder) throws IOException { throw new IOException("boom"); }
    }
}