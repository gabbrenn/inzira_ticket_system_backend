package com.inzira.admin.controllers;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;

import java.lang.management.ManagementFactory;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.inzira.admin.dtos.AdminMetricsSummary;
import com.inzira.admin.services.AdminMetricsService;
import com.inzira.shared.exceptions.ApiResponse;
import com.inzira.shared.repositories.ScheduleRepository;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/admin/metrics")
@RequiredArgsConstructor
public class AdminMetricsController {

    private final AdminMetricsService adminMetricsService;
    private final com.inzira.agency.repositories.AgencyRepository agencyRepository;
    private final ScheduleRepository scheduleRepository;
    private final com.inzira.shared.repositories.BookingRepository bookingRepository;
    private final com.inzira.shared.repositories.PaymentRepository paymentRepository;
    private final DataSource dataSource;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<AdminMetricsSummary>> getSummary() {
        AdminMetricsSummary summary = adminMetricsService.getSummary();
        return ResponseEntity.ok(new ApiResponse<>(true, "Admin metrics summary", summary));
    }

    @GetMapping("/system-health")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getSystemHealth(
            @RequestParam(required = false, defaultValue = "24") int recentHours) {
        Map<String, Object> root = new LinkedHashMap<>();

        // Metrics section
        Map<String, Object> metrics = new HashMap<>();
        long activeAgencies = agencyRepository.countByStatus("ACTIVE");
        metrics.put("activeAgencies", activeAgencies);

        LocalDate today = LocalDate.now();
        long schedulesToday = scheduleRepository.countByDepartureDate(today);
        metrics.put("schedulesToday", schedulesToday);

        LocalDateTime since = LocalDateTime.now().minusHours(recentHours);
        long bookingsLast24h = bookingRepository.countByCreatedAtBetween(since, LocalDateTime.now());
        metrics.put("bookingsLast24h", bookingsLast24h);

    // Booking latency placeholder (future: compute from booking + payment timestamps)
    metrics.put("avgBookingMs", null);

    // Payment metrics (basic counts; extend with revenue aggregates later)
    long paymentsLast24h = paymentRepository.countByCreatedAtBetween(since, LocalDateTime.now());
    metrics.put("paymentsLast24h", paymentsLast24h);
    long successfulPaymentsLast24h = paymentRepository.countByStatusAndCreatedAtBetween("SUCCESS", since, LocalDateTime.now());
    metrics.put("successfulPaymentsLast24h", successfulPaymentsLast24h);
    long failedPaymentsLast24h = paymentRepository.countByStatusAndCreatedAtBetween("FAILED", since, LocalDateTime.now());
    metrics.put("failedPaymentsLast24h", failedPaymentsLast24h);
    metrics.put("paymentSuccessRatePct", (successfulPaymentsLast24h + failedPaymentsLast24h) == 0 ? null : Math.round((successfulPaymentsLast24h * 100.0) / (successfulPaymentsLast24h + failedPaymentsLast24h)));
        root.put("metrics", metrics);

        // Database info
        Map<String, Object> dbInfo = new HashMap<>();
        try {
            if (dataSource instanceof HikariDataSource hikari) {
                dbInfo.put("status", "UP");
                dbInfo.put("product", "HikariCP");
                dbInfo.put("activeConnections", hikari.getHikariPoolMXBean() != null ? hikari.getHikariPoolMXBean().getActiveConnections() : null);
                dbInfo.put("maxConnections", hikari.getMaximumPoolSize());
                Integer active = (Integer) dbInfo.get("activeConnections");
                if (active != null) {
                    dbInfo.put("poolUtilizationPct", Math.round((active * 100.0) / hikari.getMaximumPoolSize()));
                }
                dbInfo.put("version", hikari.getDriverClassName());
            } else {
                dbInfo.put("status", "UNKNOWN");
                dbInfo.put("product", dataSource.getClass().getSimpleName());
            }
        } catch (Exception ex) {
            dbInfo.put("status", "ERROR");
            dbInfo.put("error", ex.getMessage());
        }
        root.put("database", dbInfo);

        // Components map
        Map<String, Object> components = new LinkedHashMap<>();
        components.put("api", Map.of("status", "UP"));
        components.put("database", Map.of("status", dbInfo.getOrDefault("status", "UNKNOWN")));
        components.put("events", Map.of("status", "UP"));
        // Future: mail, cache, external payment provider checks
        root.put("components", components);

        // Performance (placeholders; integrate with Micrometer / actuator later)
        Map<String, Object> perf = new LinkedHashMap<>();
        long uptimeMs = ManagementFactory.getRuntimeMXBean().getUptime();
        perf.put("uptime", formatUptime(uptimeMs));
        perf.put("requestsPerMin", null);
        perf.put("avgResponseMs", null);
        perf.put("errorRatePct", null);
        root.put("performance", perf);

        // Recent checks placeholder
        root.put("recentChecks", List.of(
            Map.of("name", "API", "status", "UP"),
            Map.of("name", "Database", "status", dbInfo.getOrDefault("status", "UNKNOWN"))
        ));

        return ResponseEntity.ok(new ApiResponse<>(true, "System health snapshot", root));
    }

    private String formatUptime(long ms) {
        long seconds = ms / 1000;
        long days = seconds / (24 * 3600);
        seconds %= (24 * 3600);
        long hours = seconds / 3600;
        seconds %= 3600;
        long minutes = seconds / 60;
        return (days > 0 ? days + "d " : "") + (hours > 0 ? hours + "h " : "") + minutes + "m";
    }
}
