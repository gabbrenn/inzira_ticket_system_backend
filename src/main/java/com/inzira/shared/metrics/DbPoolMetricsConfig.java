package com.inzira.shared.metrics;

import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;
import javax.sql.DataSource;

@Configuration
public class DbPoolMetricsConfig {

    private final DataSource dataSource;
    private final MeterRegistry registry;

    @Autowired
    public DbPoolMetricsConfig(DataSource dataSource, MeterRegistry registry) {
        this.dataSource = dataSource;
        this.registry = registry;
    }

    @PostConstruct
    public void bind() {
        if (dataSource instanceof HikariDataSource) {
            HikariDataSource ds = (HikariDataSource) dataSource;
            HikariPoolMXBean mx = ds.getHikariPoolMXBean();
            if (mx != null) {
                Gauge.builder("db.pool.threads.awaiting", mx, HikariPoolMXBean::getThreadsAwaitingConnection)
                        .description("Number of threads waiting for a DB connection")
                        .register(registry);
                Gauge.builder("db.pool.connections.active", mx, HikariPoolMXBean::getActiveConnections)
                        .description("Active DB connections")
                        .register(registry);
                Gauge.builder("db.pool.connections.idle", mx, HikariPoolMXBean::getIdleConnections)
                        .description("Idle DB connections")
                        .register(registry);
                Gauge.builder("db.pool.connections.total", mx, HikariPoolMXBean::getTotalConnections)
                        .description("Total DB connections")
                        .register(registry);
            }
        }
    }
}
