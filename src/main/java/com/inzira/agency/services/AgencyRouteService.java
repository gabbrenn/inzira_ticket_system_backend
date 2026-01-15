package com.inzira.agency.services;

import com.inzira.agency.dtos.AgencyRouteDTO;
import com.inzira.agency.entities.Agency;
import com.inzira.agency.entities.AgencyRoute;
import com.inzira.agency.mappers.AgencyRouteMapper;
import com.inzira.agency.repositories.AgencyRepository;
import com.inzira.agency.repositories.AgencyRouteRepository;
import com.inzira.shared.entities.Route;
import com.inzira.shared.entities.RoutePoint;
import com.inzira.shared.exceptions.ResourceNotFoundException;
import com.inzira.shared.repositories.RoutePointRepository;
import com.inzira.shared.repositories.RouteRepository;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Collectors;

@Service
public class AgencyRouteService {

    @Autowired
    private AgencyRouteRepository agencyRouteRepository;

    @Autowired
    private AgencyRepository agencyRepository;

    @Autowired
    private RouteRepository routeRepository;

    @Autowired
    private RoutePointRepository routePointRepository;

    @Transactional
    public AgencyRouteDTO createAgencyRoute(UUID agencyId, Long routeId, double price, List<Long> pickupPointIds, List<Long> dropPointIds) {
        // Prevent duplicate agency-route pair
        Agency agency = agencyRepository.findById(agencyId)
                .orElseThrow(() -> new EntityNotFoundException("Agency not found with ID: " + agencyId));
        
        if (agencyRouteRepository.existsByAgencyIdAndRouteId(agency.getId(), routeId)) {
            throw new IllegalArgumentException("This agency already has a route for the selected origin/destination.");
        }

        Route route = routeRepository.findById(routeId)
                .orElseThrow(() -> new EntityNotFoundException("Route not found with ID: " + routeId));

        List<RoutePoint> pickupPoints = routePointRepository.findAllById(pickupPointIds);
        if (pickupPoints.size() != pickupPointIds.size()) {
            throw new IllegalArgumentException("One or more pickup points not found");
        }

        List<RoutePoint> dropPoints = routePointRepository.findAllById(dropPointIds);
        if (dropPoints.size() != dropPointIds.size()) {
            throw new IllegalArgumentException("One or more drop points not found");
        }

        // Optional: Validate pickupPoints belong to route.originDistrict & dropPoints belong to route.destinationDistrict

        AgencyRoute agencyRoute = new AgencyRoute();
        agencyRoute.setAgency(agency);
        agencyRoute.setRoute(route);
        agencyRoute.setPrice(price);
    agencyRoute.setPickupPoints(pickupPoints.stream().collect(Collectors.toSet()));
    agencyRoute.setDropPoints(dropPoints.stream().collect(Collectors.toSet()));

        AgencyRoute saved = agencyRouteRepository.save(agencyRoute);
        return AgencyRouteMapper.toDTO(saved);
    }

    @Transactional
    public AgencyRouteDTO updateAgencyRoute(Long id, UUID agencyId, Long routeId, double price, List<Long> pickupPointIds, List<Long> dropPointIds) {
        AgencyRoute existingRoute = agencyRouteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Agency route not found with ID: " + id));

        Agency agency = agencyRepository.findById(agencyId)
                .orElseThrow(() -> new EntityNotFoundException("Agency not found with ID: " + agencyId));

        Route route = routeRepository.findById(routeId)
                .orElseThrow(() -> new EntityNotFoundException("Route not found with ID: " + routeId));

        List<RoutePoint> pickupPoints = routePointRepository.findAllById(pickupPointIds);
        if (pickupPoints.size() != pickupPointIds.size()) {
            throw new IllegalArgumentException("One or more pickup points not found");
        }

        List<RoutePoint> dropPoints = routePointRepository.findAllById(dropPointIds);
        if (dropPoints.size() != dropPointIds.size()) {
            throw new IllegalArgumentException("One or more drop points not found");
        }

        // If changing agency or route, ensure no duplicate pair will be created
        boolean changingPair = !existingRoute.getAgency().getId().equals(agency.getId()) || !existingRoute.getRoute().getId().equals(routeId);
        if (changingPair && agencyRouteRepository.existsByAgencyIdAndRouteId(agency.getId(), routeId)) {
            throw new IllegalArgumentException("This agency already has a route for the selected origin/destination.");
        }

        existingRoute.setAgency(agency);
        existingRoute.setRoute(route);
        existingRoute.setPrice(price);
    existingRoute.setPickupPoints(pickupPoints.stream().collect(Collectors.toSet()));
    existingRoute.setDropPoints(dropPoints.stream().collect(Collectors.toSet()));

        AgencyRoute updated = agencyRouteRepository.save(existingRoute);
        return AgencyRouteMapper.toDTO(updated);
    }

    @Transactional(readOnly = true)
    public List<AgencyRouteDTO> getAllAgencyRoutes() {
        return agencyRouteRepository.findAll()
                .stream()
                .map(AgencyRouteMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public AgencyRouteDTO getById(Long id) {
        AgencyRoute agencyRoute = agencyRouteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Agency route not found with ID: " + id));
        return AgencyRouteMapper.toDTO(agencyRoute);
    }

    @Transactional(readOnly = true)
    public List<AgencyRouteDTO> getRoutesByAgencyId(UUID agencyId) {
        return agencyRouteRepository.findByAgencyId(agencyId)
                .stream()
                .map(AgencyRouteMapper::toDTO)
                .collect(Collectors.toList());
    }

    public void delete(Long id) {
        if (!agencyRouteRepository.existsById(id)) {
            throw new ResourceNotFoundException("Agency route not found with ID: " + id);
        }
        agencyRouteRepository.deleteById(id);
    }
}