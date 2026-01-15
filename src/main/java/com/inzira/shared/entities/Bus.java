package com.inzira.shared.entities;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.inzira.agency.entities.Agency;
import com.inzira.agency.entities.BranchOffice;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Data
public class Bus {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String plateNumber;

    @Column(nullable = false)
    private String busType; // VIP, Normal, etc.

    @Column(nullable = false)
    private Integer capacity;

    @Column(nullable = false)
    private String status; // ACTIVE, MAINTENANCE, INACTIVE

    @ManyToOne(optional = false)
    @JoinColumn(name = "agency_id")
    private Agency agency;

    // The branch office where the bus is normally based
    @ManyToOne(optional = false)
    @JoinColumn(name = "home_location_id")
    private BranchOffice homeLocation;

    // The branch office where the bus is currently located (may differ while in transit)
    @ManyToOne(optional = false)
    @JoinColumn(name = "current_location_id")
    private BranchOffice currentLocation;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    public Bus() {}
}