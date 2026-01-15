package com.inzira.shared.repositories;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.inzira.shared.entities.Bus;

@Repository
public interface BusRepository extends JpaRepository<Bus, Long> {
    List<Bus> findByAgencyId(UUID agencyId);
    List<Bus> findByStatus(String status);
    boolean existsByPlateNumber(String plateNumber);
    List<Bus> findByAgencyIdAndStatus(UUID agencyId, String status);
    List<Bus> findByCurrentLocationIdAndStatus(Long branchId, String status);
    List<Bus> findByCurrentLocationId(Long branchId);
}