package com.inzira.shared.repositories;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.inzira.shared.entities.Driver;

@Repository
public interface DriverRepository extends JpaRepository<Driver, UUID> {
    List<Driver> findByAgencyId(UUID agencyId);
    List<Driver> findByStatus(String status);
    boolean existsByEmail(String email);
    boolean existsByLicenseNumber(String licenseNumber);
    Optional<Driver> findByEmail(String email);
    List<Driver> findByAgencyIdAndStatus(UUID agencyId, String status);
    List<Driver> findByCurrentLocationIdAndStatus(Long branchId, String status);
    List<Driver> findByCurrentLocationId(Long branchId);
}