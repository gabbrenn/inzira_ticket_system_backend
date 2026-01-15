package com.inzira.agency.repositories;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.inzira.agency.entities.AgencyRoute;

public interface AgencyRouteRepository extends JpaRepository<AgencyRoute, Long> {

    @EntityGraph(attributePaths = {"route.origin", "route.destination", "agency"})
    List<AgencyRoute> findByRouteId(Long routeId);

    @EntityGraph(attributePaths = {"route.origin", "route.destination", "agency"})
    List<AgencyRoute> findByRouteOriginIdAndRouteDestinationId(Long originDistrictId, Long destinationDistrictId);

    @EntityGraph(attributePaths = {"route.origin", "route.destination", "agency"})
    List<AgencyRoute> findByAgencyId(UUID agencyId);

    @Override
    @EntityGraph(attributePaths = {"route.origin", "route.destination", "agency"})
    List<AgencyRoute> findAll();

    @Override
    @EntityGraph(attributePaths = {"route.origin", "route.destination", "agency"})
    Optional<AgencyRoute> findById(Long id);

    boolean existsByAgencyIdAndRouteId(UUID agencyId, Long routeId);
}
