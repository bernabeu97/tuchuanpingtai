package com.videoiot.controller;

import com.videoiot.common.ApiResponse;
import com.videoiot.common.Db;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final Db db;

    public DashboardController(Db db) {
        this.db = db;
    }

    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview() {
        Map<String, Object> data = new LinkedHashMap<>();
        long totalDevices = db.count("SELECT COUNT(*) FROM device");
        long onlineDevices = db.count("SELECT COUNT(*) FROM device WHERE status='ONLINE'");
        long pendingAlerts = db.count("SELECT COUNT(*) FROM alert_event WHERE status='PENDING'");
        long totalRecordings = db.count("SELECT COUNT(*) FROM recording");
        long todayAlerts = db.count("SELECT COUNT(*) FROM alert_event WHERE DATE(occurred_at)=CURDATE()");
        long pendingApprovals = db.count("SELECT COUNT(*) FROM sys_export_approval WHERE status='PENDING'");
        double onlineRate = totalDevices == 0 ? 0 : Math.round(onlineDevices * 10000.0 / totalDevices) / 100.0;
        data.put("totalDevices", totalDevices);
        data.put("onlineDevices", onlineDevices);
        data.put("onlineRate", onlineRate);
        data.put("pendingAlerts", pendingAlerts);
        data.put("todayAlerts", todayAlerts);
        data.put("totalRecordings", totalRecordings);
        data.put("pendingApprovals", pendingApprovals);
        data.put("storageUsedTb", db.one("SELECT COALESCE(SUM(used_tb),0) v FROM storage_node") == null ? 0 : db.one("SELECT COALESCE(SUM(used_tb),0) v FROM storage_node").get("v"));
        data.put("storageTotalTb", db.one("SELECT COALESCE(SUM(total_tb),0) v FROM storage_node") == null ? 0 : db.one("SELECT COALESCE(SUM(total_tb),0) v FROM storage_node").get("v"));
        data.put("deviceGroups", db.count("SELECT COUNT(*) FROM device_group"));
        data.put("streamSessions", db.count("SELECT COUNT(*) FROM stream_session WHERE status='ACTIVE'"));
        return ApiResponse.ok(data);
    }

    @GetMapping("/device-status")
    public ApiResponse<List<Map<String, Object>>> deviceStatus() {
        return ApiResponse.ok(db.query("SELECT d.id,d.code,d.name,d.protocol,d.status,d.online_rate,d.ip,d.group_id,g.name group_name FROM device d LEFT JOIN device_group g ON g.id=d.group_id ORDER BY d.id"));
    }

    @GetMapping("/alert-trend")
    public ApiResponse<Map<String, Object>> alertTrend() {
        List<String> days = new ArrayList<>();
        List<Long> counts = new ArrayList<>();
        List<Long> handled = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            String day = java.time.LocalDate.now().minusDays(i).toString();
            days.add(day.substring(5));
            counts.add(db.count("SELECT COUNT(*) FROM alert_event WHERE DATE(occurred_at)=?", day));
            handled.add(db.count("SELECT COUNT(*) FROM alert_event WHERE DATE(occurred_at)=? AND status IN ('HANDLED','CLOSED')", day));
        }
        Map<String, Object> data = new HashMap<>();
        data.put("days", days);
        data.put("counts", counts);
        data.put("handled", handled);
        return ApiResponse.ok(data);
    }

    @GetMapping("/bandwidth")
    public ApiResponse<Map<String, Object>> bandwidth() {
        List<String> hours = new ArrayList<>();
        List<Integer> main = new ArrayList<>();
        List<Integer> sub = new ArrayList<>();
        List<Map<String, Object>> rows = db.query("SELECT DATE_FORMAT(sampled_at,'%H:00') h, SUM(bitrate_kbps) total FROM link_quality WHERE sampled_at >= DATE_SUB(NOW(), INTERVAL 24 HOUR) GROUP BY h ORDER BY h");
        for (Map<String, Object> r : rows) {
            hours.add(String.valueOf(r.get("h")));
            int total = ((Number) r.get("total")).intValue();
            main.add(total);
            sub.add((int) (total * 0.25));
        }
        if (hours.isEmpty()) {
            for (int i = 0; i < 12; i++) {
                hours.add(String.format("%02d:00", (i * 2) % 24));
                main.add(4200 + i * 180);
                sub.add(1050 + i * 45);
            }
        }
        Map<String, Object> data = new HashMap<>();
        data.put("hours", hours);
        data.put("main", main);
        data.put("sub", sub);
        return ApiResponse.ok(data);
    }

    @GetMapping("/alert-types")
    public ApiResponse<List<Map<String, Object>>> alertTypes() {
        return ApiResponse.ok(db.query("SELECT alert_type name, COUNT(*) value FROM alert_event GROUP BY alert_type ORDER BY value DESC"));
    }

    @GetMapping("/notices")
    public ApiResponse<List<Map<String, Object>>> notices() {
        return ApiResponse.ok(db.query("SELECT * FROM sys_notice ORDER BY id DESC LIMIT 10"));
    }

    @GetMapping("/quick-stats")
    public ApiResponse<Map<String, Object>> quickStats() {
        Map<String, Object> data = new HashMap<>();
        data.put("storage", db.query("SELECT * FROM storage_node ORDER BY id"));
        data.put("services", db.query("SELECT * FROM service_status ORDER BY id"));
        data.put("recentAudit", db.query("SELECT * FROM sys_audit_log ORDER BY id DESC LIMIT 8"));
        data.put("pendingApprovals", db.query("SELECT * FROM sys_export_approval WHERE status='PENDING' ORDER BY id DESC LIMIT 5"));
        return ApiResponse.ok(data);
    }
}
