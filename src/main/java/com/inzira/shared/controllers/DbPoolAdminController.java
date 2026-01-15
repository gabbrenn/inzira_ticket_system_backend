package com.inzira.shared.controllers;

import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/dbpool")
public class DbPoolAdminController {

    private final DataSource dataSource;

    @Autowired
    public DbPoolAdminController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping("/metrics")
    public ResponseEntity<Map<String, Object>> metrics() {
        Map<String, Object> m = new HashMap<>();
        HikariPoolMXBean mx = getMxBean();
        if (mx != null) {
            m.put("active", mx.getActiveConnections());
            m.put("idle", mx.getIdleConnections());
            m.put("total", mx.getTotalConnections());
            m.put("threadsAwaiting", mx.getThreadsAwaitingConnection());
        } else {
            m.put("message", "Not a HikariDataSource");
        }
        return ResponseEntity.ok(m);
    }

    @PostMapping("/soft-evict")
    public ResponseEntity<Map<String, Object>> softEvict() {
        HikariPoolMXBean mx = getMxBean();
        Map<String, Object> r = new HashMap<>();
        if (mx != null) {
            mx.softEvictConnections();
            r.put("status", "ok");
            r.put("message", "Soft evicted connections; pool will re-initialize idle ones");
        } else {
            r.put("status", "noop");
        }
        return ResponseEntity.ok(r);
    }

    private HikariPoolMXBean getMxBean() {
        if (dataSource instanceof HikariDataSource) {
            return ((HikariDataSource) dataSource).getHikariPoolMXBean();
        }
        return null;
    }
}
