package com.inzira.shared.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.inzira.shared.entities.Booking;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {
    List<Booking> findByCustomerId(Long customerId);
    List<Booking> findByScheduleId(Long scheduleId);
    Optional<Booking> findByBookingReference(String bookingReference);
    List<Booking> findByStatus(String status);
    List<Booking> findByCustomerIdAndStatus(Long customerId, String status);

    long countByScheduleId(Long scheduleId);

    long countByStatus(String status);

    long countByCreatedAtBetween(java.time.LocalDateTime start, java.time.LocalDateTime end);

    // Cleanup support: find old unpaid bookings
    java.util.List<Booking> findByStatusAndPaymentStatusAndCreatedAtBefore(String status, String paymentStatus, java.time.LocalDateTime cutoff);

    // Find pending unpaid bookings older than cutoff (seat hold expiry)
    java.util.List<Booking> findByStatusAndPaymentStatusAndCreatedAtBefore(String status, String paymentStatus, java.time.OffsetDateTime cutoff);

    // Trends moved to controller to remain DB-agnostic

    // Top agencies by bookings
    @Query("select a.id, a.agencyName, count(b.id) from Booking b join b.schedule s join s.agencyRoute ar join ar.agency a where b.createdAt between :start and :end group by a.id, a.agencyName order by count(b.id) desc")
    java.util.List<Object[]> topAgenciesByBookings(@Param("start") java.time.LocalDateTime start, @Param("end") java.time.LocalDateTime end);

    // Top routes by bookings
    @Query("select r.id, concat(d1.name,' -> ', d2.name) as routeName, count(b.id) from Booking b join b.schedule s join s.agencyRoute ar join ar.route r join r.origin d1 join r.destination d2 where b.createdAt between :start and :end group by r.id, d1.name, d2.name order by count(b.id) desc")
    java.util.List<Object[]> topRoutesByBookings(@Param("start") java.time.LocalDateTime start, @Param("end") java.time.LocalDateTime end);

    // Peak booking hours (hour bucket). Use PostgreSQL-compatible date_part('hour', ...). For MySQL, consider a conditional native query.
    @Query("select function('date_part','hour', b.createdAt) as hr, count(b.id) from Booking b where b.createdAt between :start and :end group by function('date_part','hour', b.createdAt) order by count(b.id) desc")
    java.util.List<Object[]> peakBookingHours(@Param("start") java.time.LocalDateTime start, @Param("end") java.time.LocalDateTime end);
}