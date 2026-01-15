package com.inzira.shared.events;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class ScheduleEventsListener {
    private static final Logger log = LoggerFactory.getLogger(ScheduleEventsListener.class);

    @EventListener
    public void handleArrival(ScheduleArrivalEvent event) {
        // Placeholder: integrate notification/email/websocket later
        log.info("Schedule {} arrived at branch {} (bus={}, driver={})", event.scheduleId(), event.destinationBranchId(), event.busId(), event.driverId());
    }
}