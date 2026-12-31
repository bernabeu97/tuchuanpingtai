package com.videoiot.controller;

import com.videoiot.common.ApiResponse;
import com.videoiot.common.BizException;
import com.videoiot.common.Db;
import com.videoiot.security.AuthContext;
import com.videoiot.service.AuditService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/alert")
public class AlertController {
    private final Db db;
    private final AuditService audit;

    public AlertController(Db db, AuditService audit) {
        this.db = db;
        this.audit = audit;
    }

    @GetMapping("/rules")
    public ApiResponse<List<Map<String, Object>>> rules() {
        return ApiResponse.ok(db.query("SELECT r.*, d.name device_name FROM alert_rule r LEFT JOIN device d ON d.id=r.device_id ORDER BY r.id"));
    }

    @PostMapping("/rules")
    public ApiResponse<Map<String, Object>> addRule(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        if (name.isEmpty()) throw new BizException("规则名称不能为空");
        long id = db.insert("INSERT INTO alert_rule(name,alert_type,device_id,region_json,threshold,level,model_name,enabled) VALUES(?,?,?,?,?,?,?,?)",
                name, body.getOrDefault("alertType", "INTRUSION"), body.get("deviceId"), body.getOrDefault("regionJson", "[]"),
                body.getOrDefault("threshold", 0.6), body.getOrDefault("level", "MEDIUM"),
                body.getOrDefault("modelName", "yolov8n"), body.getOrDefault("enabled", 1));
        audit.log("智能告警", "新增告警规则", name, "类型 " + body.getOrDefault("alertType", "INTRUSION"));
        return ApiResponse.ok(db.one("SELECT * FROM alert_rule WHERE id=?", id));
    }

    @PutMapping("/rules/{id}")
    public ApiResponse<Map<String, Object>> updateRule(@PathVariable long id, @RequestBody Map<String, Object> body) {
        Map<String, Object> r = db.one("SELECT * FROM alert_rule WHERE id=?", id);
        if (r == null) throw new BizException("规则不存在");
        db.update("UPDATE alert_rule SET name=?,alert_type=?,device_id=?,region_json=?,threshold=?,level=?,model_name=?,enabled=? WHERE id=?",
                body.getOrDefault("name", r.get("name")), body.getOrDefault("alertType", r.get("alert_type")),
                body.getOrDefault("deviceId", r.get("device_id")), body.getOrDefault("regionJson", r.get("region_json")),
                body.getOrDefault("threshold", r.get("threshold")), body.getOrDefault("level", r.get("level")),
                body.getOrDefault("modelName", r.get("model_name")), body.getOrDefault("enabled", r.get("enabled")), id);
        audit.log("智能告警", "修改告警规则", String.valueOf(r.get("name")), "更新规则");
        return ApiResponse.ok(db.one("SELECT * FROM alert_rule WHERE id=?", id));
    }

    @DeleteMapping("/rules/{id}")
    public ApiResponse<Void> deleteRule(@PathVariable long id) {
        db.update("DELETE FROM alert_rule WHERE id=?", id);
        audit.log("智能告警", "删除告警规则", String.valueOf(id), "删除规则");
        return ApiResponse.ok();
    }

    @GetMapping("/events")
    public ApiResponse<Map<String, Object>> events(@RequestParam(required = false) String status,
                                                   @RequestParam(required = false) String alertType,
                                                   @RequestParam(required = false) String level,
                                                   @RequestParam(required = false) Long deviceId,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(defaultValue = "1") int page,
                                                   @RequestParam(defaultValue = "20") int size) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (status != null && !status.isBlank() && !"ALL".equals(status)) { where.append(" AND e.status=?"); args.add(status); }
        if (alertType != null && !alertType.isBlank() && !"ALL".equals(alertType)) { where.append(" AND e.alert_type=?"); args.add(alertType); }
        if (level != null && !level.isBlank() && !"ALL".equals(level)) { where.append(" AND e.level=?"); args.add(level); }
        if (deviceId != null) { where.append(" AND e.device_id=?"); args.add(deviceId); }
        if (keyword != null && !keyword.isBlank()) { where.append(" AND (e.title LIKE ? OR e.alert_no LIKE ? OR e.description LIKE ?)"); args.add("%" + keyword + "%"); args.add("%" + keyword + "%"); args.add("%" + keyword + "%"); }
        long total = db.count("SELECT COUNT(*) FROM alert_event e" + where, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size); pageArgs.add((page - 1) * size);
        List<Map<String, Object>> rows = db.query(
                "SELECT e.*, d.name device_name, d.code device_code FROM alert_event e LEFT JOIN device d ON d.id=e.device_id" + where + " ORDER BY e.occurred_at DESC LIMIT ? OFFSET ?",
                pageArgs.toArray());
        Map<String, Object> data = new HashMap<>();
        data.put("total", total);
        data.put("rows", rows);
        data.put("pending", db.count("SELECT COUNT(*) FROM alert_event WHERE status='PENDING'"));
        data.put("handling", db.count("SELECT COUNT(*) FROM alert_event WHERE status='HANDLING'"));
        data.put("handled", db.count("SELECT COUNT(*) FROM alert_event WHERE status IN ('HANDLED','CLOSED')"));
        data.put("today", db.count("SELECT COUNT(*) FROM alert_event WHERE DATE(occurred_at)=CURDATE()"));
        data.put("typeStats", db.query("SELECT alert_type, COUNT(*) count FROM alert_event GROUP BY alert_type"));
        data.put("devices", db.query("SELECT id,name FROM device ORDER BY id"));
        return ApiResponse.ok(data);
    }

    @GetMapping("/events/{id}")
    public ApiResponse<Map<String, Object>> eventDetail(@PathVariable long id) {
        Map<String, Object> e = db.one("SELECT e.*, d.name device_name, d.code device_code FROM alert_event e LEFT JOIN device d ON d.id=e.device_id WHERE e.id=?", id);
        if (e == null) throw new BizException("告警事件不存在");
        e.put("logs", db.query("SELECT * FROM alert_dispose_log WHERE event_id=? ORDER BY id", id));
        return ApiResponse.ok(e);
    }

    @PostMapping("/events/{id}/dispose")
    public ApiResponse<Map<String, Object>> dispose(@PathVariable long id, @RequestBody Map<String, Object> body) {
        Map<String, Object> e = db.one("SELECT * FROM alert_event WHERE id=?", id);
        if (e == null) throw new BizException("告警事件不存在");
        String action = String.valueOf(body.getOrDefault("action", "HANDLE")).toUpperCase();
        String remark = String.valueOf(body.getOrDefault("remark", ""));
        String status = "CONFIRM".equals(action) ? "HANDLING" : ("CLOSE".equals(action) ? "CLOSED" : "HANDLED");
        db.update("UPDATE alert_event SET status=?, handler=?, handle_remark=?, handled_at=? WHERE id=?",
                status, AuthContext.username(), remark, LocalDateTime.now(), id);
        db.update("INSERT INTO alert_dispose_log(event_id,action,operator,remark) VALUES(?,?,?,?)", id, action, AuthContext.username(), remark);
        audit.log("智能告警", "处置告警", String.valueOf(e.get("alert_no")), action + " " + remark);
        return ApiResponse.ok(db.one("SELECT * FROM alert_event WHERE id=?", id));
    }

    @PostMapping("/events/{id}/push")
    public ApiResponse<Map<String, Object>> push(@PathVariable long id) {
        Map<String, Object> e = db.one("SELECT * FROM alert_event WHERE id=?", id);
        if (e == null) throw new BizException("告警事件不存在");
        List<Map<String, Object>> links = db.query("SELECT * FROM platform_link WHERE status='CONNECTED'");
        for (Map<String, Object> l : links) {
            db.update("INSERT INTO link_push_log(link_id,event_id,status,response_ms,detail) VALUES(?,?,?,?,?)", l.get("id"), id, "SUCCESS", 120, "推送告警事件");
            db.update("UPDATE platform_link SET last_push_at=?, push_count=push_count+1 WHERE id=?", LocalDateTime.now(), l.get("id"));
        }
        db.update("UPDATE alert_event SET pushed=1 WHERE id=?", id);
        audit.log("平台联动", "告警推送", String.valueOf(e.get("alert_no")), "推送至 " + links.size() + " 个平台");
        Map<String, Object> res = new HashMap<>();
        res.put("ok", true);
        res.put("pushed", links.size());
        return ApiResponse.ok(res);
    }

    @GetMapping("/stats")
    public ApiResponse<Map<String, Object>> stats() {
        Map<String, Object> data = new HashMap<>();
        data.put("byType", db.query("SELECT alert_type name, COUNT(*) value FROM alert_event GROUP BY alert_type ORDER BY value DESC"));
        data.put("byLevel", db.query("SELECT level name, COUNT(*) value FROM alert_event GROUP BY level"));
        data.put("byStatus", db.query("SELECT status name, COUNT(*) value FROM alert_event GROUP BY status"));
        data.put("byDay", db.query("SELECT DATE_FORMAT(occurred_at,'%m-%d') name, COUNT(*) value FROM alert_event WHERE occurred_at>=DATE_SUB(NOW(), INTERVAL 7 DAY) GROUP BY name ORDER BY name"));
        data.put("topDevices", db.query("SELECT d.name name, COUNT(*) value FROM alert_event e JOIN device d ON d.id=e.device_id GROUP BY d.name ORDER BY value DESC LIMIT 8"));
        return ApiResponse.ok(data);
    }
}
