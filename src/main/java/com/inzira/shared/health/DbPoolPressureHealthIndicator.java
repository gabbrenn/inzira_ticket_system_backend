package com.inzira.shared.health;

import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

/**
 * Marks the application as UNHEALTHY when DB pool has threads awaiting connections for too long.
 * Liveness stays OK; readiness should fail to let orchestrator stop routing traffic.
 */
@Component("dbPoolPressure")
public class DbPoolPressureHealthIndicator implements HealthIndicator {

    private final DataSource dataSource;
    // Thresholds (can be externalized if needed)
    private static final int AWAITING_THRESHOLD = 0; // any waiting thread is a signal
    private static final long BREACH_DURATION_MS = 30_000; // 30 seconds sustained

    private volatile long firstBreachTs = -1;

    @Autowired
    public DbPoolPressureHealthIndicator(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Health health() {
        HikariPoolMXBean mx = getMxBean();
        if (mx == null) {
            return Health.up().withDetail("message", "Not Hikari").build();
        }
        int awaiting = mx.getThreadsAwaitingConnection();
        long now = System.currentTimeMillis();
        if (awaiting > AWAITING_THRESHOLD) {
            if (firstBreachTs < 0) firstBreachTs = now; // start breach window
            long elapsed = now - firstBreachTs;
            if (elapsed >= BREACH_DURATION_MS) {
                return Health.down()
                        .withDetail("threadsAwaiting", awaiting)
                        .withDetail("active", mx.getActiveConnections())
                        .withDetail("idle", mx.getIdleConnections())
                        .withDetail("total", mx.getTotalConnections())
                        .withDetail("breachMs", elapsed)
                        .build();
            }
            // Warning but still UP (grace period)
            return Health.up()
                    .withDetail("threadsAwaiting", awaiting)
                    .withDetail("graceRemainingMs", BREACH_DURATION_MS - elapsed)
                    .build();
        } else {
            firstBreachTs = -1; // reset
            return Health.up().withDetail("threadsAwaiting", 0).build();
        }
    }

    private HikariPoolMXBean getMxBean() {
        if (dataSource instanceof HikariDataSource) {
            return ((HikariDataSource) dataSource).getHikariPoolMXBean();
        }
        return null;
    }
}
