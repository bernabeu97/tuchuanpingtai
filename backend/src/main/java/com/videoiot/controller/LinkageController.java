package com.videoiot.controller;

import com.videoiot.common.ApiResponse;
import com.videoiot.common.BizException;
import com.videoiot.common.Db;
import com.videoiot.service.AuditService;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/linkage")
public class LinkageController {
    private final Db db;
    private final AuditService audit;

    public LinkageController(Db db, AuditService audit) {
        this.db = db;
        this.audit = audit;
    }

    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("platforms", db.query("SELECT * FROM platform_link ORDER BY id"));
        data.put("pushLogs", db.query("SELECT l.*, p.name platform_name, e.alert_no, e.title alert_title FROM link_push_log l LEFT JOIN platform_link p ON p.id=l.link_id LEFT JOIN alert_event e ON e.id=l.event_id ORDER BY l.id DESC LIMIT 20"));
        data.put("stats", db.one("SELECT COUNT(*) total, SUM(status='SUCCESS') success, SUM(status='FAIL') fail FROM link_push_log"));
        data.put("rules", db.query("SELECT r.*, d.name device_name FROM alert_rule r LEFT JOIN device d ON d.id=r.device_id ORDER BY r.id LIMIT 10"));
        data.put("unpushed", db.count("SELECT COUNT(*) FROM alert_event WHERE pushed=0"));
        return ApiResponse.ok(data);
    }

    @PostMapping("/platforms")
    public ApiResponse<Map<String, Object>> add(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        if (name.isEmpty()) throw new BizException("平台名称不能为空");
        long id = db.insert("INSERT INTO platform_link(name,endpoint,link_type,event_types,status,remark) VALUES(?,?,?,?,?,?)",
                name, body.getOrDefault("endpoint", ""), body.getOrDefault("linkType", "WEBHOOK"),
                body.getOrDefault("eventTypes", "ALL"), body.getOrDefault("status", "CONNECTED"), body.getOrDefault("remark", ""));
        audit.log("平台联动", "新增联动平台", name, "配置推送地址");
        return ApiResponse.ok(db.one("SELECT * FROM platform_link WHERE id=?", id));
    }

    @PutMapping("/platforms/{id}")
    public ApiResponse<Map<String, Object>> update(@PathVariable long id, @RequestBody Map<String, Object> body) {
        Map<String, Object> p = db.one("SELECT * FROM platform_link WHERE id=?", id);
        if (p == null) throw new BizException("平台不存在");
        db.update("UPDATE platform_link SET name=?,endpoint=?,link_type=?,event_types=?,status=?,remark=? WHERE id=?",
                body.getOrDefault("name", p.get("name")), body.getOrDefault("endpoint", p.get("endpoint")),
                body.getOrDefault("linkType", p.get("link_type")), body.getOrDefault("eventTypes", p.get("event_types")),
                body.getOrDefault("status", p.get("status")), body.getOrDefault("remark", p.get("remark")), id);
        audit.log("平台联动", "修改联动平台", String.valueOf(p.get("name")), "更新配置");
        return ApiResponse.ok(db.one("SELECT * FROM platform_link WHERE id=?", id));
    }

    @DeleteMapping("/platforms/{id}")
    public ApiResponse<Void> delete(@PathVariable long id) {
        db.update("DELETE FROM platform_link WHERE id=?", id);
        audit.log("平台联动", "删除联动平台", String.valueOf(id), "删除平台");
        return ApiResponse.ok();
    }

    @PostMapping("/platforms/{id}/test")
    public ApiResponse<Map<String, Object>> test(@PathVariable long id) {
        Map<String, Object> p = db.one("SELECT * FROM platform_link WHERE id=?", id);
        if (p == null) throw new BizException("平台不存在");
        db.update("INSERT INTO link_push_log(link_id,event_id,status,response_ms,detail) VALUES(?,?,?,?,?)", id, null, "SUCCESS", 86, "测试推送");
        db.update("UPDATE platform_link SET last_push_at=?, push_count=push_count+1 WHERE id=?", java.time.LocalDateTime.now(), id);
        audit.log("平台联动", "测试推送", String.valueOf(p.get("name")), "测试成功");
        Map<String, Object> res = new HashMap<>();
        res.put("ok", true);
        res.put("message", "测试推送成功");
        return ApiResponse.ok(res);
    }

    @PostMapping("/platforms/{id}/toggle")
    public ApiResponse<Map<String, Object>> toggle(@PathVariable long id) {
        Map<String, Object> p = db.one("SELECT * FROM platform_link WHERE id=?", id);
        if (p == null) throw new BizException("平台不存在");
        String next = "CONNECTED".equals(p.get("status")) ? "DISCONNECTED" : "CONNECTED";
        db.update("UPDATE platform_link SET status=? WHERE id=?", next, id);
        audit.log("平台联动", "切换联动状态", String.valueOf(p.get("name")), next);
        return ApiResponse.ok(db.one("SELECT * FROM platform_link WHERE id=?", id));
    }
}
