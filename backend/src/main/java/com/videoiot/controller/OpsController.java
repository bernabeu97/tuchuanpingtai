package com.videoiot.controller;

import com.videoiot.common.ApiResponse;
import com.videoiot.common.BizException;
import com.videoiot.common.Db;
import com.videoiot.service.AuditService;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/ops")
public class OpsController {
    private final Db db;
    private final AuditService audit;

    public OpsController(Db db, AuditService audit) {
        this.db = db;
        this.audit = audit;
    }

    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("services", db.query("SELECT * FROM service_status ORDER BY id"));
        data.put("storage", db.query("SELECT * FROM storage_node ORDER BY id"));
        data.put("devices", db.one("SELECT COUNT(*) total, SUM(status='ONLINE') online, SUM(status='OFFLINE') offline, SUM(status='ALARM') alarm FROM device"));
        data.put("alerts", db.one("SELECT COUNT(*) total, SUM(status='PENDING') pending FROM alert_event"));
        data.put("backups", db.query("SELECT * FROM sys_backup ORDER BY id DESC LIMIT 10"));
        data.put("configs", db.query("SELECT * FROM sys_config ORDER BY id"));
        data.put("linkSummary", db.one("SELECT AVG(quality_score) score, AVG(packet_loss) loss, AVG(latency_ms) latency FROM link_quality"));
        return ApiResponse.ok(data);
    }

    @GetMapping("/logs")
    public ApiResponse<Map<String, Object>> logs(@RequestParam(required = false) String keyword,
                                                 @RequestParam(required = false) String module,
                                                 @RequestParam(required = false) String result,
                                                 @RequestParam(required = false) String startDate,
                                                 @RequestParam(required = false) String endDate,
                                                 @RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) { where.append(" AND (username LIKE ? OR action LIKE ? OR target LIKE ? OR detail LIKE ?)"); for (int i = 0; i < 4; i++) args.add("%" + keyword + "%"); }
        if (module != null && !module.isBlank() && !"ALL".equals(module)) { where.append(" AND module=?"); args.add(module); }
        if (result != null && !result.isBlank() && !"ALL".equals(result)) { where.append(" AND result=?"); args.add(result); }
        if (startDate != null && !startDate.isBlank()) { where.append(" AND created_at>=?"); args.add(startDate + " 00:00:00"); }
        if (endDate != null && !endDate.isBlank()) { where.append(" AND created_at<=?"); args.add(endDate + " 23:59:59"); }
        long total = db.count("SELECT COUNT(*) FROM sys_audit_log" + where, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size); pageArgs.add((page - 1) * size);
        List<Map<String, Object>> rows = db.query("SELECT * FROM sys_audit_log" + where + " ORDER BY id DESC LIMIT ? OFFSET ?", pageArgs.toArray());
        Map<String, Object> data = new HashMap<>();
        data.put("total", total);
        data.put("rows", rows);
        data.put("modules", db.query("SELECT DISTINCT module FROM sys_audit_log ORDER BY module"));
        data.put("retentionDays", db.one("SELECT audit_retention_days v FROM sys_login_policy LIMIT 1"));
        return ApiResponse.ok(data);
    }

    @PostMapping("/configs")
    public ApiResponse<Map<String, Object>> saveConfig(@RequestBody Map<String, Object> body) {
        String key = String.valueOf(body.getOrDefault("cfgKey", "")).trim();
        if (key.isEmpty()) throw new BizException("配置键不能为空");
        String value = String.valueOf(body.getOrDefault("cfgValue", ""));
        Map<String, Object> exist = db.one("SELECT * FROM sys_config WHERE cfg_key=?", key);
        if (exist == null) {
            db.insert("INSERT INTO sys_config(cfg_key,cfg_value,remark) VALUES(?,?,?)", key, value, body.getOrDefault("remark", ""));
        } else {
            db.update("UPDATE sys_config SET cfg_value=?, remark=? WHERE cfg_key=?", value, body.getOrDefault("remark", exist.get("remark")), key);
        }
        audit.log("系统运维", "修改系统参数", key, "值 " + value);
        return ApiResponse.ok(db.one("SELECT * FROM sys_config WHERE cfg_key=?", key));
    }

    @PostMapping("/service/{id}/restart")
    public ApiResponse<Map<String, Object>> restart(@PathVariable long id) {
        Map<String, Object> s = db.one("SELECT * FROM service_status WHERE id=?", id);
        if (s == null) throw new BizException("服务不存在");
        db.update("UPDATE service_status SET status='UP', uptime_hours=0, updated_at=NOW() WHERE id=?", id);
        audit.log("系统运维", "重启服务", String.valueOf(s.get("name")), "服务重启");
        return ApiResponse.ok(db.one("SELECT * FROM service_status WHERE id=?", id));
    }
}
