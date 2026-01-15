package com.inzira.shared.repositories;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.inzira.shared.entities.Schedule;

@Repository
public interface ScheduleRepository extends JpaRepository<Schedule, Long> {
    List<Schedule> findByDepartureDateAndStatus(LocalDate departureDate, String status);
    // Needed for admin metrics (daily schedules count)
    long countByDepartureDate(LocalDate departureDate);
    
    @Query("SELECT s FROM Schedule s WHERE s.agencyRoute.route.origin.id = :originId " +
           "AND s.agencyRoute.route.destination.id = :destinationId " +
           "AND s.departureDate = :departureDate AND s.status = :status " +
           "AND (:agencyId IS NULL OR s.agencyRoute.agency.id = :agencyId)")
    List<Schedule> findAvailableSchedules(@Param("originId") Long originId, 
                                        @Param("destinationId") Long destinationId,
                                        @Param("departureDate") LocalDate departureDate,
                                        @Param("status") String status,
                                        @Param("agencyId") UUID agencyId);
    
    List<Schedule> findByBusIdAndDepartureDate(Long busId, LocalDate departureDate);
    List<Schedule> findByDriverIdAndDepartureDate(UUID driverId, LocalDate departureDate);
    @EntityGraph(attributePaths = {
        "agencyRoute",
        "agencyRoute.route",
        "agencyRoute.route.origin",
        "agencyRoute.route.destination",
        "agencyRoute.agency",
        "bus",
        "driver"
    })
    List<Schedule> findByAgencyRouteAgencyId(UUID agencyId);
    @EntityGraph(attributePaths = {"bus", "driver", "agencyRoute", "agencyRoute.route", "agencyRoute.route.origin", "agencyRoute.route.destination", "agencyRoute.agency"})
    List<Schedule> findByDriverId(UUID driverId);

    // For validation: last schedule for a bus up to (and including) a given departure date
    Optional<Schedule> findTopByBusIdAndDepartureDateLessThanEqualOrderByDepartureDateDescDepartureTimeDesc(Long busId, LocalDate departureDate);

    // For validation: last schedule for a driver up to (and including) a given departure date
    Optional<Schedule> findTopByDriverIdAndDepartureDateLessThanEqualOrderByDepartureDateDescDepartureTimeDesc(UUID driverId, LocalDate departureDate);

    @Override
    @EntityGraph(attributePaths = {"bus", "driver", "agencyRoute", "agencyRoute.route", "agencyRoute.route.origin", "agencyRoute.route.destination", "agencyRoute.agency"})
    Optional<Schedule> findById(Long id);
}