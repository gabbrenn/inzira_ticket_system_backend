package com.inzira.agency.repositories;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.inzira.agency.entities.BranchOffice;

@Repository
public interface BranchOfficeRepository extends JpaRepository<BranchOffice, Long> {
    List<BranchOffice> findByAgencyId(UUID agencyId);
    List<BranchOffice> findByAgencyIdAndStatus(UUID agencyId, String status);
    boolean existsByOfficeNameAndAgencyId(String officeName, UUID agencyId);
}