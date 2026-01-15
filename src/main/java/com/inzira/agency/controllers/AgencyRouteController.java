package com.inzira.agency.controllers;

import java.util.UUID;
import com.inzira.agency.dtos.AgencyRouteDTO;
// Removed direct entity and mapper imports for read endpoints; service returns DTOs
import com.inzira.agency.services.AgencyRouteService;
import com.inzira.shared.exceptions.ApiResponse;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/agency/routes")
public class AgencyRouteController {

    @Autowired
    private AgencyRouteService agencyRouteService;

    @PostMapping
    public ResponseEntity<ApiResponse<AgencyRouteDTO>> createAgencyRoute(@RequestBody Map<String, Object> request) {
        UUID agencyId = UUID.fromString(request.get("agencyId").toString());
        Long routeId = Long.valueOf(request.get("routeId").toString());
        double price = Double.parseDouble(request.get("price").toString());

        @SuppressWarnings("unchecked")
        List<Integer> pickupPointInts = (List<Integer>) request.get("pickupPointIds");
        List<Long> pickupPointIds = pickupPointInts.stream().map(Long::valueOf).toList();

        @SuppressWarnings("unchecked")
        List<Integer> dropPointInts = (List<Integer>) request.get("dropPointIds");
        List<Long> dropPointIds = dropPointInts.stream().map(Long::valueOf).toList();

    AgencyRouteDTO dto = agencyRouteService.createAgencyRoute(agencyId, routeId, price, pickupPointIds, dropPointIds);
        
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(new ApiResponse<>(true, "Agency route created successfully", dto));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<AgencyRouteDTO>>> getAllAgencyRoutes() {
        List<AgencyRouteDTO> dtoList = agencyRouteService.getAllAgencyRoutes();

        String message = dtoList.isEmpty() ? "No agency routes found" : "Agency routes retrieved successfully";
        return ResponseEntity.ok(new ApiResponse<>(true, message, dtoList));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AgencyRouteDTO>> getAgencyRouteById(@PathVariable Long id) {
        AgencyRouteDTO dto = agencyRouteService.getById(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Agency route found", dto));
    }

    @GetMapping("/agency/{agencyId}")
    public ResponseEntity<ApiResponse<List<AgencyRouteDTO>>> getRoutesByAgency(@PathVariable UUID agencyId) {
        List<AgencyRouteDTO> dtoList = agencyRouteService.getRoutesByAgencyId(agencyId);
        
        String message = dtoList.isEmpty() ? "No routes found for this agency" : "Agency routes retrieved successfully";
        return ResponseEntity.ok(new ApiResponse<>(true, message, dtoList));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AgencyRouteDTO>> updateAgencyRoute(@PathVariable Long id, @RequestBody Map<String, Object> request) {
        UUID agencyId = UUID.fromString(request.get("agencyId").toString());
        Long routeId = Long.valueOf(request.get("routeId").toString());
        double price = Double.parseDouble(request.get("price").toString());

        @SuppressWarnings("unchecked")
        List<Integer> pickupPointInts = (List<Integer>) request.get("pickupPointIds");
        List<Long> pickupPointIds = pickupPointInts.stream().map(Long::valueOf).toList();

        @SuppressWarnings("unchecked")
        List<Integer> dropPointInts = (List<Integer>) request.get("dropPointIds");
        List<Long> dropPointIds = dropPointInts.stream().map(Long::valueOf).toList();

    AgencyRouteDTO dto = agencyRouteService.updateAgencyRoute(id, agencyId, routeId, price, pickupPointIds, dropPointIds);
        
        return ResponseEntity.ok(new ApiResponse<>(true, "Agency route updated successfully", dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteAgencyRoute(@PathVariable Long id) {
        agencyRouteService.delete(id);
        return ResponseEntity.ok(new ApiResponse<>(true, "Agency route deleted successfully"));
    }
}