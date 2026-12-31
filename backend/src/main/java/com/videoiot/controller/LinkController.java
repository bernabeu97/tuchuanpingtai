package com.videoiot.controller;

import com.videoiot.common.ApiResponse;
import com.videoiot.common.Db;
import com.videoiot.service.AuditService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/link")
public class LinkController {
    private final Db db;
    private final AuditService audit;

    public LinkController(Db db, AuditService audit) {
        this.db = db;
        this.audit = audit;
    }

    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview() {
        Map<String, Object> data = new LinkedHashMap<>();
        Map<String, Object> agg = db.one("SELECT COUNT(*) total, AVG(quality_score) avg_score, AVG(packet_loss) avg_loss, AVG(latency_ms) avg_latency, AVG(jitter_ms) avg_jitter, SUM(reconnect_count) reconnects, SUM(resend_pending) resend FROM link_quality");
        data.put("summary", agg);
        data.put("items", db.query("SELECT l.*, d.name device_name, d.code device_code, d.protocol, d.status device_status FROM link_quality l JOIN device d ON d.id=l.device_id WHERE l.id IN (SELECT MAX(id) FROM link_quality GROUP BY device_id) ORDER BY l.quality_score ASC"));
        data.put("reconnectLogs", db.query("SELECT l.*, d.name device_name FROM link_quality l JOIN device d ON d.id=l.device_id WHERE l.reconnect_count>0 ORDER BY l.id DESC LIMIT 10"));
        return ApiResponse.ok(data);
    }

    @GetMapping("/device/{deviceId}")
    public ApiResponse<List<Map<String, Object>>> deviceLink(@PathVariable long deviceId) {
        return ApiResponse.ok(db.query("SELECT * FROM link_quality WHERE device_id=? ORDER BY sampled_at DESC LIMIT 48", deviceId));
    }

    @PostMapping("/reconnect/{deviceId}")
    public ApiResponse<Map<String, Object>> reconnect(@PathVariable long deviceId) {
        db.update("UPDATE link_quality SET reconnect_count=reconnect_count+1 WHERE device_id=?", deviceId);
        db.update("UPDATE device SET status='ONLINE', last_heartbeat=? WHERE id=?", LocalDateTime.now(), deviceId);
        audit.log("链路保障", "手动重连", String.valueOf(deviceId), "触发断链重连");
        Map<String, Object> res = new HashMap<>();
        res.put("ok", true);
        return ApiResponse.ok(res);
    }

    @GetMapping("/stats")
    public ApiResponse<Map<String, Object>> stats() {
        Map<String, Object> data = new HashMap<>();
        data.put("trend", db.query("SELECT DATE_FORMAT(sampled_at,'%H:%i') t, AVG(quality_score) score, AVG(latency_ms) latency, AVG(packet_loss) loss, AVG(jitter_ms) jitter FROM link_quality GROUP BY t ORDER BY t DESC LIMIT 24"));
        data.put("distribution", db.query("SELECT CASE WHEN quality_score>=90 THEN '优' WHEN quality_score>=75 THEN '良' WHEN quality_score>=60 THEN '中' ELSE '差' END level, COUNT(*) count FROM link_quality l WHERE l.id IN (SELECT MAX(id) FROM link_quality GROUP BY device_id) GROUP BY level"));
        data.put("edgeCache", db.query("SELECT d.name device_name, l.edge_cache_mb, l.resend_pending, l.reconnect_count FROM link_quality l JOIN device d ON d.id=l.device_id WHERE l.id IN (SELECT MAX(id) FROM link_quality GROUP BY device_id) ORDER BY l.edge_cache_mb DESC LIMIT 10"));
        return ApiResponse.ok(data);
    }
}
