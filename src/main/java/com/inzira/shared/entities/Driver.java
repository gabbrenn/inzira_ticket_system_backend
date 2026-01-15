package com.inzira.shared.entities;

import java.time.LocalDateTime;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.inzira.agency.entities.Agency;
import com.inzira.agency.entities.BranchOffice;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Data
public class Driver {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String firstName;

    @Column(nullable = false)
    private String lastName;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String phoneNumber;

    @Column(nullable = false, unique = true)
    private String licenseNumber;

    @Column(nullable = false)
    private String status; // ACTIVE, INACTIVE, SUSPENDED

    @ManyToOne(optional = false)
    @JoinColumn(name = "agency_id")
    private Agency agency;

    // The branch office where the driver is normally based
    @ManyToOne(optional = false)
    @JoinColumn(name = "home_location_id")
    private BranchOffice homeLocation;

    // The branch office where the driver is currently located
    @ManyToOne(optional = false)
    @JoinColumn(name = "current_location_id")
    private BranchOffice currentLocation;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    public Driver() {}
}