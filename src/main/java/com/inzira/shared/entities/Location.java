package com.inzira.shared.entities;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import lombok.Data;
import java.util.List;
import jakarta.persistence.EnumType;

@Entity
@Data
@Table(name = "locations")
public class Location {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    private LocationType type; // PROVINCE, DISTRICT, SECTOR, STATION

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Location parent; // If type is STATION, parent is a DISTRICT

    @OneToMany(mappedBy = "parent")
    private List<Location> subLocations;

    // Helpful for Map Integration
    private Double latitude;
    private Double longitude;

    public enum LocationType {
        PROVINCE, DISTRICT, CITY_CENTER, BUS_STATION
    }
}
    

