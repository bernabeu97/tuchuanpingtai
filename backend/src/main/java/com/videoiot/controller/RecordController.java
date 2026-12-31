package com.videoiot.controller;

import com.videoiot.common.ApiResponse;
import com.videoiot.common.BizException;
import com.videoiot.common.Db;
import com.videoiot.security.AuthContext;
import com.videoiot.service.AuditService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
@RequestMapping("/api/record")
public class RecordController {
    private final Db db;
    private final AuditService audit;

    public RecordController(Db db, AuditService audit) {
        this.db = db;
        this.audit = audit;
    }

    @GetMapping("/plans")
    public ApiResponse<List<Map<String, Object>>> plans() {
        return ApiResponse.ok(db.query("SELECT p.*, g.name group_name, d.name device_name FROM record_plan p LEFT JOIN device_group g ON g.id=p.device_group_id LEFT JOIN device d ON d.id=p.device_id ORDER BY p.id"));
    }

    @PostMapping("/plans")
    public ApiResponse<Map<String, Object>> addPlan(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        if (name.isEmpty()) throw new BizException("计划名称不能为空");
        long id = db.insert("INSERT INTO record_plan(name,device_group_id,device_id,week_days,start_time,end_time,record_type,retention_days,enabled) VALUES(?,?,?,?,?,?,?,?,?)",
                name, body.getOrDefault("deviceGroupId", null), body.getOrDefault("deviceId", null),
                body.getOrDefault("weekDays", "1,2,3,4,5,6,7"), body.getOrDefault("startTime", "00:00"),
                body.getOrDefault("endTime", "23:59"), body.getOrDefault("recordType", "CONTINUOUS"),
                body.getOrDefault("retentionDays", 30), body.getOrDefault("enabled", 1));
        audit.log("录像管理", "新增录像计划", name, "保存计划");
        return ApiResponse.ok(db.one("SELECT * FROM record_plan WHERE id=?", id));
    }

    @PutMapping("/plans/{id}")
    public ApiResponse<Map<String, Object>> updatePlan(@PathVariable long id, @RequestBody Map<String, Object> body) {
        Map<String, Object> p = db.one("SELECT * FROM record_plan WHERE id=?", id);
        if (p == null) throw new BizException("录像计划不存在");
        db.update("UPDATE record_plan SET name=?,week_days=?,start_time=?,end_time=?,record_type=?,retention_days=?,enabled=? WHERE id=?",
                body.getOrDefault("name", p.get("name")), body.getOrDefault("weekDays", p.get("week_days")),
                body.getOrDefault("startTime", p.get("start_time")), body.getOrDefault("endTime", p.get("end_time")),
                body.getOrDefault("recordType", p.get("record_type")), body.getOrDefault("retentionDays", p.get("retention_days")),
                body.getOrDefault("enabled", p.get("enabled")), id);
        audit.log("录像管理", "修改录像计划", String.valueOf(p.get("name")), "更新计划");
        return ApiResponse.ok(db.one("SELECT * FROM record_plan WHERE id=?", id));
    }

    @DeleteMapping("/plans/{id}")
    public ApiResponse<Void> deletePlan(@PathVariable long id) {
        db.update("DELETE FROM record_plan WHERE id=?", id);
        audit.log("录像管理", "删除录像计划", String.valueOf(id), "删除计划");
        return ApiResponse.ok();
    }

    @GetMapping("/list")
    public ApiResponse<Map<String, Object>> list(@RequestParam(required = false) Long deviceId,
                                                 @RequestParam(required = false) String startDate,
                                                 @RequestParam(required = false) String endDate,
                                                 @RequestParam(required = false) String recordType,
                                                 @RequestParam(required = false) String keyword,
                                                 @RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (deviceId != null) { where.append(" AND r.device_id=?"); args.add(deviceId); }
        if (startDate != null && !startDate.isBlank()) { where.append(" AND r.start_time>=?"); args.add(startDate + " 00:00:00"); }
        if (endDate != null && !endDate.isBlank()) { where.append(" AND r.start_time<=?"); args.add(endDate + " 23:59:59"); }
        if (recordType != null && !recordType.isBlank() && !"ALL".equals(recordType)) { where.append(" AND r.record_type=?"); args.add(recordType); }
        if (keyword != null && !keyword.isBlank()) { where.append(" AND (r.file_name LIKE ? OR d.name LIKE ?)"); args.add("%" + keyword + "%"); args.add("%" + keyword + "%"); }
        long total = db.count("SELECT COUNT(*) FROM recording r JOIN device d ON d.id=r.device_id" + where, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size); pageArgs.add((page - 1) * size);
        List<Map<String, Object>> rows = db.query(
                "SELECT r.*, d.name device_name, d.code device_code FROM recording r JOIN device d ON d.id=r.device_id" + where + " ORDER BY r.start_time DESC LIMIT ? OFFSET ?",
                pageArgs.toArray());
        Map<String, Object> data = new HashMap<>();
        data.put("total", total);
        data.put("rows", rows);
        data.put("devices", db.query("SELECT id, name, code FROM device ORDER BY id"));
        data.put("storage", db.query("SELECT * FROM storage_node ORDER BY id"));
        return ApiResponse.ok(data);
    }

    @PostMapping("/export")
    public ApiResponse<Map<String, Object>> export(@RequestBody Map<String, Object> body) {
        Long recordingId = body.get("recordingId") == null ? null : ((Number) body.get("recordingId")).longValue();
        Map<String, Object> rec = recordingId == null ? null : db.one("SELECT * FROM recording WHERE id=?", recordingId);
        if (rec == null) throw new BizException("录像不存在");
        String title = "录像片段导出-" + rec.get("file_name");
        long id = db.insert("INSERT INTO sys_export_approval(title,export_type,biz_id,applicant_id,applicant,reason,scope,status) VALUES(?,?,?,?,?,?,?,?)",
                title, "RECORD", recordingId, AuthContext.get().userId, AuthContext.username(),
                body.getOrDefault("reason", "取证导出"), body.getOrDefault("scope", "录像片段 " + rec.get("file_name")), "PENDING");
        audit.log("录像管理", "申请片段导出", String.valueOf(rec.get("file_name")), "进入审批流程");
        Map<String, Object> res = new HashMap<>();
        res.put("approvalId", id);
        res.put("message", "导出申请已提交审批");
        return ApiResponse.ok(res);
    }
}
