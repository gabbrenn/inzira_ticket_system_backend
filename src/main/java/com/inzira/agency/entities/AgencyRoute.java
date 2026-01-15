package com.inzira.agency.entities;

import jakarta.persistence.*;
import lombok.Data;

import java.util.Set;

import com.inzira.shared.entities.Route;
import com.inzira.shared.entities.RoutePoint;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@Data
@Table(
    name = "agency_route",
    uniqueConstraints = @UniqueConstraint(name = "uk_agency_route_agency_route", columnNames = {"agency_id", "route_id"})
)
public class AgencyRoute {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Agency agency;

    @ManyToOne(optional = false)
    private Route route;

    private double price;

    @ManyToMany
    @JoinTable(
        name = "agency_route_pickup_points",
        joinColumns = @JoinColumn(name = "agency_route_id"),
        inverseJoinColumns = @JoinColumn(name = "route_point_id")
    )
    @JsonIgnore
    private Set<RoutePoint> pickupPoints;

    @ManyToMany
    @JoinTable(
        name = "agency_route_drop_points",
        joinColumns = @JoinColumn(name = "agency_route_id"),
        inverseJoinColumns = @JoinColumn(name = "route_point_id")
    )
    @JsonIgnore
    private Set<RoutePoint> dropPoints;
}
