package com.inzira.driver.services;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.inzira.shared.entities.Schedule;
import com.inzira.shared.exceptions.ResourceNotFoundException;
import com.inzira.shared.repositories.DriverRepository;
import com.inzira.shared.repositories.ScheduleRepository;

@Service
public class DriverDashboardService {

    @Autowired
    private ScheduleRepository scheduleRepository;

    @Autowired
    private DriverRepository driverRepository;

    public List<Schedule> getDriverSchedules(UUID driverId) {
        // Validate driver exists
        driverRepository.findById(driverId)
            .orElseThrow(() -> new ResourceNotFoundException("Driver not found"));

        return scheduleRepository.findByDriverId(driverId);
    }

    public List<Schedule> getTodaySchedules(UUID driverId) {
        // Validate driver exists
        driverRepository.findById(driverId)
            .orElseThrow(() -> new ResourceNotFoundException("Driver not found"));

        LocalDate today = LocalDate.now();
        return scheduleRepository.findByDriverIdAndDepartureDate(driverId, today);
    }

    public List<Schedule> getUpcomingSchedules(UUID driverId) {
        // Validate driver exists
        driverRepository.findById(driverId)
            .orElseThrow(() -> new ResourceNotFoundException("Driver not found"));

        LocalDate today = LocalDate.now();
        return scheduleRepository.findByDriverId(driverId)
            .stream()
            .filter(schedule -> schedule.getDepartureDate().isAfter(today) || 
                              (schedule.getDepartureDate().equals(today) && "SCHEDULED".equals(schedule.getStatus())))
            .toList();
    }

    public List<Schedule> getSchedulesByDate(UUID driverId, LocalDate date) {
        // Validate driver exists
        driverRepository.findById(driverId)
            .orElseThrow(() -> new ResourceNotFoundException("Driver not found"));

        return scheduleRepository.findByDriverIdAndDepartureDate(driverId, date);
    }
}