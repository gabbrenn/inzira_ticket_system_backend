package com.inzira.shared.events;

import java.util.UUID;

/**
 * Lightweight event object published on schedule arrival.
 */
public record ScheduleArrivalEvent(Long scheduleId, Long busId, UUID driverId, Long destinationBranchId) {}