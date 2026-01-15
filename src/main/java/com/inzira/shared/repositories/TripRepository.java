package com.inzira.shared.repositories;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.inzira.shared.entities.Trip;

@Repository
public interface TripRepository extends JpaRepository<Trip, Long> {
    List<Trip> findByBusIdAndStatusIn(Long busId, List<String> statuses);
    List<Trip> findByDriverIdAndStatusIn(UUID driverId, List<String> statuses);
    List<Trip> findByOriginIdAndStatus(Long originId, String status);
    List<Trip> findByDestinationIdAndStatus(Long destinationId, String status);
    List<Trip> findByExpectedArrivalTimeBetween(LocalDateTime start, LocalDateTime end);
}