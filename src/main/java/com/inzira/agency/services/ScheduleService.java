package com.inzira.agency.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.inzira.agency.entities.AgencyRoute;
import com.inzira.agency.repositories.AgencyRouteRepository;
import com.inzira.shared.entities.Bus;
import com.inzira.shared.entities.Driver;
import com.inzira.shared.entities.Schedule;
import com.inzira.agency.entities.BranchOffice;
import com.inzira.shared.exceptions.ResourceNotFoundException;
import com.inzira.shared.repositories.BookingRepository;
import com.inzira.shared.repositories.BusRepository;
import com.inzira.shared.repositories.DriverRepository;
import com.inzira.shared.repositories.ScheduleRepository;
import org.springframework.context.ApplicationEventPublisher;
import com.inzira.shared.events.ScheduleArrivalEvent;

@Service
public class ScheduleService {

    @Autowired
    private ScheduleRepository scheduleRepository;

    @Autowired
    private AgencyRouteRepository agencyRouteRepository;

    @Autowired
    private BusRepository busRepository;

    @Autowired
    private DriverRepository driverRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    public Schedule createSchedule(Schedule schedule) {
        // Validate agency route exists
        AgencyRoute agencyRoute = agencyRouteRepository.findById(schedule.getAgencyRoute().getId())
            .orElseThrow(() -> new ResourceNotFoundException("Agency route not found"));

        // Validate bus exists and is available
        Bus bus = busRepository.findById(schedule.getBus().getId())
            .orElseThrow(() -> new ResourceNotFoundException("Bus not found"));

        if (!"ACTIVE".equals(bus.getStatus())) {
            throw new IllegalArgumentException("Bus is not active");
        }

        // Validate driver exists and is available
        Driver driver = driverRepository.findById(schedule.getDriver().getId())
            .orElseThrow(() -> new ResourceNotFoundException("Driver not found"));

        if (!"ACTIVE".equals(driver.getStatus())) {
            throw new IllegalArgumentException("Driver is not active");
        }

        validateChronology(bus, driver, schedule.getDepartureDate(), schedule.getDepartureTime(), null);

        // Location consistency: ensure bus & driver currently at origin (branch) if possible.
        // Long originBranchId = agencyRoute.getRoute().getOrigin().getId();
        // if (bus.getCurrentLocation() != null && bus.getCurrentLocation().getId() != null && !bus.getCurrentLocation().getId().equals(originBranchId)) {
        //     throw new IllegalStateException("Bus current location does not match origin branch");
        // }
        // if (driver.getCurrentLocation() != null && driver.getCurrentLocation().getId() != null && !driver.getCurrentLocation().getId().equals(originBranchId)) {
        //     throw new IllegalStateException("Driver current location does not match origin branch");
        // }

        schedule.setAgencyRoute(agencyRoute);
        schedule.setBus(bus);
        schedule.setDriver(driver);
        schedule.setAvailableSeats(bus.getCapacity()); // Initialize with bus capacity
        schedule.setStatus("SCHEDULED"); // Default status
        return scheduleRepository.save(schedule);
    }

    public List<Schedule> getAllSchedules() {
        return scheduleRepository.findAll();
    }

    public Schedule getScheduleById(Long id) {
        return scheduleRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Schedule not found with ID: " + id));
    }

    public List<Schedule> getSchedulesByAgency(UUID agencyId) {
        return scheduleRepository.findByAgencyRouteAgencyId(agencyId);
    }

    public List<Schedule> searchSchedules(Long originId, Long destinationId, LocalDate departureDate) {
        return scheduleRepository.findAvailableSchedules(originId, destinationId, departureDate, "SCHEDULED", null);
    }

    public List<Schedule> searchSchedulesByAgency(Long originId, Long destinationId, LocalDate departureDate, UUID agencyId) {
        return scheduleRepository.findAvailableSchedules(originId, destinationId, departureDate, "SCHEDULED", agencyId);
    }

    public Schedule updateSchedule(Long id, Schedule updatedSchedule) {
        Schedule existingSchedule = scheduleRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Schedule not found with ID: " + id));

        // Only allow updates if schedule is still in SCHEDULED status
        if (!"SCHEDULED".equals(existingSchedule.getStatus())) {
            throw new IllegalArgumentException("Cannot update schedule that is not in SCHEDULED status");
        }

    // Validate chronology relative to other schedules for same bus/driver (ignoring itself)
    validateChronology(existingSchedule.getBus(), existingSchedule.getDriver(),
        updatedSchedule.getDepartureDate(), updatedSchedule.getDepartureTime(), existingSchedule.getId());

    existingSchedule.setDepartureDate(updatedSchedule.getDepartureDate());
    existingSchedule.setDepartureTime(updatedSchedule.getDepartureTime());
    existingSchedule.setArrivalTime(updatedSchedule.getArrivalTime());

        return scheduleRepository.save(existingSchedule);
    }

    public void cancelSchedule(Long id) {
        Schedule schedule = scheduleRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Schedule not found with ID: " + id));

        if (!"SCHEDULED".equals(schedule.getStatus())) {
            throw new IllegalArgumentException("Can only cancel scheduled trips");
        }

        schedule.setStatus("CANCELLED");
        scheduleRepository.save(schedule);
    }

    public void deleteSchedule(Long id) {
        Schedule schedule = scheduleRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Schedule not found with ID: " + id));

        if (!"SCHEDULED".equals(schedule.getStatus()) && !"CANCELLED".equals(schedule.getStatus())) {
            throw new IllegalArgumentException("Cannot delete schedule that has departed or arrived");
        }

        // Business rule: do not allow delete if bookings exist
        long bookingCount = bookingRepository.countByScheduleId(id);
        if (bookingCount > 0) {
            throw new IllegalStateException("Cannot delete schedule because there are " + bookingCount + " booking(s) referencing it. Cancel the schedule instead.");
        }

        scheduleRepository.deleteById(id);
    }

    /**
     * Reassign bus/driver and optionally times in one operation with validation.
     */
    public Schedule reassign(Long id, Long busId, UUID driverId, LocalDate departureDate, LocalTime departureTime,
                             LocalTime arrivalTime) {
        Schedule existing = scheduleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule not found with ID: " + id));

        if (!"SCHEDULED".equals(existing.getStatus())) {
            throw new IllegalArgumentException("Cannot reassign schedule that is not in SCHEDULED status");
        }

        Bus bus = existing.getBus();
        Driver driver = existing.getDriver();
        if (busId != null && !busId.equals(bus.getId())) {
            bus = busRepository.findById(busId)
                    .orElseThrow(() -> new ResourceNotFoundException("Bus not found"));
            if (!"ACTIVE".equals(bus.getStatus())) throw new IllegalArgumentException("Bus is not active");
        }
        if (driverId != null && !driverId.equals(driver.getId())) {
            driver = driverRepository.findById(driverId)
                    .orElseThrow(() -> new ResourceNotFoundException("Driver not found"));
            if (!"ACTIVE".equals(driver.getStatus())) throw new IllegalArgumentException("Driver is not active");
        }

        LocalDate newDate = departureDate != null ? departureDate : existing.getDepartureDate();
        LocalTime newDepTime = departureTime != null ? departureTime : existing.getDepartureTime();
        LocalTime newArrTime = arrivalTime != null ? arrivalTime : existing.getArrivalTime();

        validateChronology(bus, driver, newDate, newDepTime, existing.getId());

        existing.setBus(bus);
        existing.setDriver(driver);
        existing.setDepartureDate(newDate);
        existing.setDepartureTime(newDepTime);
        existing.setArrivalTime(newArrTime);
        return scheduleRepository.save(existing);
    }

    /**
     * Ensure the proposed departure (date+time) is strictly after the last arrival of any
     * existing schedule for both bus and driver (excluding current schedule id if provided).
     */
    private void validateChronology(Bus bus, Driver driver, LocalDate proposedDate, LocalTime proposedDepTime, Long ignoreScheduleId) {
        // Fetch recent schedules for bus & driver (simple approach: by date <= proposedDate)
        scheduleRepository.findTopByBusIdAndDepartureDateLessThanEqualOrderByDepartureDateDescDepartureTimeDesc(bus.getId(), proposedDate)
                .ifPresent(last -> checkTimeConflict(last, proposedDate, proposedDepTime, ignoreScheduleId, "bus"));
        scheduleRepository.findTopByDriverIdAndDepartureDateLessThanEqualOrderByDepartureDateDescDepartureTimeDesc(driver.getId(), proposedDate)
                .ifPresent(last -> checkTimeConflict(last, proposedDate, proposedDepTime, ignoreScheduleId, "driver"));
    }

    private void checkTimeConflict(Schedule last, LocalDate proposedDate, LocalTime proposedDepTime, Long ignoreScheduleId, String resourceLabel) {
        if (ignoreScheduleId != null && last.getId().equals(ignoreScheduleId)) return; // ignore self
        // Construct last arrival date-time (same date model assumption)
        LocalDateTime lastArrival = LocalDateTime.of(last.getDepartureDate(), last.getArrivalTime());
        LocalDateTime proposedStart = LocalDateTime.of(proposedDate, proposedDepTime);
        if (!proposedStart.isAfter(lastArrival)) {
            throw new IllegalArgumentException("Proposed departure must be after last " + resourceLabel + " arrival (" + lastArrival + ")");
        }
    }

    /**
     * Mark a schedule as departed: set schedule status to DEPARTED and resource statuses to IN_TRANSIT.
     */
    public Schedule markDeparted(Long scheduleId) {
        Schedule schedule = getScheduleById(scheduleId);
        if (!"SCHEDULED".equals(schedule.getStatus())) {
            throw new IllegalStateException("Only SCHEDULED schedules can depart");
        }
        // Re-check location at departure time for safety
        Long originBranchId = schedule.getAgencyRoute().getRoute().getOrigin().getId();
        Bus bus = schedule.getBus();
        Driver driver = schedule.getDriver();
        if (bus.getCurrentLocation() != null && !bus.getCurrentLocation().getId().equals(originBranchId)) {
            throw new IllegalStateException("Bus is not at the origin branch at departure time");
        }
        if (driver.getCurrentLocation() != null && !driver.getCurrentLocation().getId().equals(originBranchId)) {
            throw new IllegalStateException("Driver is not at the origin branch at departure time");
        }
        schedule.setStatus("DEPARTED");
        bus.setStatus("IN_TRANSIT");
        driver.setStatus("IN_TRANSIT");
        busRepository.save(bus);
        driverRepository.save(driver);
        return scheduleRepository.save(schedule);
    }

    /**
     * Mark a schedule as arrived: set schedule status to ARRIVED, update current locations if provided.
     */
    public Schedule markArrived(Long scheduleId, Long destinationBranchId) {
        Schedule schedule = getScheduleById(scheduleId);
        if (!"DEPARTED".equals(schedule.getStatus())) {
            throw new IllegalStateException("Only DEPARTED schedules can arrive");
        }
        schedule.setStatus("ARRIVED");
        Bus bus = schedule.getBus();
        Driver driver = schedule.getDriver();
        if (destinationBranchId == null) {
            // Attempt to derive from agencyRoute.route.destination if its district maps to a branch
            try {
                Long derived = schedule.getAgencyRoute().getRoute().getDestination().getId();
                destinationBranchId = derived; // assumes a branch id equals district id (adjust mapping if needed)
            } catch (Exception ignored) {
                // leave unchanged if derivation fails
            }
        }
        if (destinationBranchId != null) {
            BranchOffice dest = new BranchOffice();
            dest.setId(destinationBranchId);
            bus.setCurrentLocation(dest);
            driver.setCurrentLocation(dest);
        }
        bus.setStatus("ACTIVE");
        driver.setStatus("ACTIVE");
        busRepository.save(bus);
        driverRepository.save(driver);
        Schedule saved = scheduleRepository.save(schedule);
        if (destinationBranchId != null) {
            eventPublisher.publishEvent(new ScheduleArrivalEvent(saved.getId(), bus.getId(), driver.getId(), destinationBranchId));
        }
        return saved;
    }
}