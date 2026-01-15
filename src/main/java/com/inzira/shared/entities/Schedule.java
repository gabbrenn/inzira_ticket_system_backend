package com.inzira.shared.entities;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.inzira.agency.entities.AgencyRoute;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Data
public class Schedule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "agency_route_id")
    private AgencyRoute agencyRoute;

    @ManyToOne(optional = false)
    @JoinColumn(name = "bus_id")
    @JsonIgnoreProperties({"homeLocation", "currentLocation", "agency"})
    private Bus bus;

    @ManyToOne(optional = false)
    @JoinColumn(name = "driver_id")
    @JsonIgnoreProperties({"homeLocation", "currentLocation", "agency", "password"})
    private Driver driver;

    @Column(nullable = false)
    private LocalDate departureDate;

    @Column(nullable = false)
    private LocalTime departureTime;

    @Column(nullable = false)
    private LocalTime arrivalTime;

    @Column(nullable = false)
    private Integer availableSeats;

    @Column(nullable = false)
    private String status; // SCHEDULED, DEPARTED, ARRIVED, CANCELLED

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    public Schedule() {}
}