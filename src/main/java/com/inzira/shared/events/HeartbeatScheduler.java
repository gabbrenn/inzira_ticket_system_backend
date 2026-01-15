package com.inzira.shared.events;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * Emits periodic HEARTBEAT events to keep SSE connections alive and allow clients to detect disconnects.
 */
@Component
@RequiredArgsConstructor
public class HeartbeatScheduler {

    private final BookingEventsPublisher publisher;

    // Every 25 seconds – below many proxy idle timeouts (30s+) and not too chatty
    @Scheduled(fixedRate = 25_000)
    public void emitHeartbeat() {
        publisher.heartbeat();
    }
}
