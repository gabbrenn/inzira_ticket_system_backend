package com.inzira.agency.entities;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.inzira.shared.entities.District;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Data
public class BranchOffice {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String officeName;

    @Column(nullable = false)
    private String address;

    @Column(nullable = false)
    private String phoneNumber;

    private String email;

    @Column(nullable = false)
    private String status; // ACTIVE, INACTIVE

    @ManyToOne(optional = false)
    @JoinColumn(name = "agency_id")
    @JsonIgnoreProperties({"branches"})
    private Agency agency;

    @ManyToOne(optional = false)
    @JoinColumn(name = "district_id")
    @JsonIgnoreProperties({"province", "locations"})
    private District district;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    public BranchOffice() {}
}