package com.inzira.agency.repositories;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.inzira.agency.entities.Agent;

@Repository
public interface AgentRepository extends JpaRepository<Agent, UUID> {
    List<Agent> findByAgencyId(UUID agencyId);
    List<Agent> findByBranchOfficeId(Long branchOfficeId);
    List<Agent> findByAgencyIdAndStatus(UUID agencyId, String status);
    boolean existsByEmail(String email);
    Optional<Agent> findByEmail(String email);
}