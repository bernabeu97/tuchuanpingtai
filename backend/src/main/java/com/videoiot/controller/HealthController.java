package com.videoiot.controller;

import com.videoiot.common.ApiResponse;
import com.videoiot.common.Db;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class HealthController {
    private final Db db;

    public HealthController(Db db) {
        this.db = db;
    }

    @GetMapping("/health")
    public ApiResponse<Map<String, Object>> health() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "UP");
        data.put("service", "video-platform");
        data.put("time", LocalDateTime.now().toString());
        try {
            data.put("db", db.count("SELECT 1") > 0 ? "UP" : "DOWN");
            data.put("devices", db.count("SELECT COUNT(*) FROM device"));
            data.put("alerts", db.count("SELECT COUNT(*) FROM alert_event"));
        } catch (Exception e) {
            data.put("db", "DOWN");
        }
        return ApiResponse.ok(data);
    }
}
