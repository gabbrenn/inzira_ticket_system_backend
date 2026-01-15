package com.inzira.agency.services;

import com.inzira.agency.entities.AgencyRoute;
import com.inzira.agency.repositories.AgencyRouteRepository;
import com.inzira.shared.entities.Route;
import com.inzira.shared.entities.Bus;
import com.inzira.shared.entities.Driver;
import com.inzira.shared.entities.Schedule;
import com.inzira.shared.entities.District;
import com.inzira.shared.repositories.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class ScheduleServiceTest {

    private ScheduleRepository scheduleRepository;
    private AgencyRouteRepository agencyRouteRepository;
    private BusRepository busRepository;
    private DriverRepository driverRepository;
    private BookingRepository bookingRepository;
    private ApplicationEventPublisher eventPublisher;
    private ScheduleService service;

    private AgencyRoute route;
    private Bus bus;
    private Driver driver;
    private District origin;
    private District dest;

    @BeforeEach
    void setup() {
        scheduleRepository = mock(ScheduleRepository.class);
        agencyRouteRepository = mock(AgencyRouteRepository.class);
        busRepository = mock(BusRepository.class);
        driverRepository = mock(DriverRepository.class);
        bookingRepository = mock(BookingRepository.class);
        eventPublisher = mock(ApplicationEventPublisher.class);
        service = new ScheduleService();

        // Inject mocks via reflection (no constructor in existing code)
        try {
            java.lang.reflect.Field f;
            (f = ScheduleService.class.getDeclaredField("scheduleRepository")).setAccessible(true); f.set(service, scheduleRepository);
            (f = ScheduleService.class.getDeclaredField("agencyRouteRepository")).setAccessible(true); f.set(service, agencyRouteRepository);
            (f = ScheduleService.class.getDeclaredField("busRepository")).setAccessible(true); f.set(service, busRepository);
            (f = ScheduleService.class.getDeclaredField("driverRepository")).setAccessible(true); f.set(service, driverRepository);
            (f = ScheduleService.class.getDeclaredField("bookingRepository")).setAccessible(true); f.set(service, bookingRepository);
            (f = ScheduleService.class.getDeclaredField("eventPublisher")).setAccessible(true); f.set(service, eventPublisher);
        } catch (Exception e) { throw new RuntimeException(e); }

        origin = new District(); origin.setId(11L);
        dest = new District(); dest.setId(22L);
    Route r = new Route();
        r.setOrigin(origin); r.setDestination(dest);
        route = new AgencyRoute();
        route.setRoute(r);
        route.setId(5L);

        bus = new Bus(); bus.setId(100L); bus.setStatus("ACTIVE");
        Driver d = new Driver(); d.setId(200L); d.setStatus("ACTIVE");
        driver = d;
        // mimic currentLocation alignment with origin
        try {
            var bo = new com.inzira.agency.entities.BranchOffice(); bo.setId(11L);
            bus.setCurrentLocation(bo);
            driver.setCurrentLocation(bo);
        } catch (Exception ignored) {}
    }

    @Test
    @DisplayName("markDeparted transitions schedule and resources")
    void testMarkDeparted() {
        Schedule s = new Schedule();
        s.setId(1L);
        s.setStatus("SCHEDULED");
        s.setBus(bus);
        s.setDriver(driver);
        s.setAgencyRoute(route);

        when(scheduleRepository.findById(1L)).thenReturn(Optional.of(s));
        when(scheduleRepository.save(any(Schedule.class))).thenAnswer(inv -> inv.getArgument(0));

        Schedule departed = service.markDeparted(1L);
        assertEquals("DEPARTED", departed.getStatus());
        assertEquals("IN_TRANSIT", bus.getStatus());
        assertEquals("IN_TRANSIT", driver.getStatus());
        verify(busRepository).save(bus);
        verify(driverRepository).save(driver);
    }

    @Test
    @DisplayName("markArrived sets ACTIVE and publishes event")
    void testMarkArrived() {
        Schedule s = new Schedule();
        s.setId(2L);
        s.setStatus("DEPARTED");
        s.setBus(bus); bus.setStatus("IN_TRANSIT");
        s.setDriver(driver); driver.setStatus("IN_TRANSIT");
        s.setAgencyRoute(route);

        when(scheduleRepository.findById(2L)).thenReturn(Optional.of(s));
        when(scheduleRepository.save(any(Schedule.class))).thenAnswer(inv -> inv.getArgument(0));

        Schedule arrived = service.markArrived(2L, null); // will auto-derive
        assertEquals("ARRIVED", arrived.getStatus());
        assertEquals("ACTIVE", bus.getStatus());
        assertEquals("ACTIVE", driver.getStatus());
        verify(busRepository).save(bus);
        verify(driverRepository).save(driver);
        // capture event
        ArgumentCaptor<Object> evtCap = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, atLeastOnce()).publishEvent(evtCap.capture());
        assertTrue(evtCap.getAllValues().stream().anyMatch(e -> e.getClass().getSimpleName().contains("ScheduleArrivalEvent")));
    }
}