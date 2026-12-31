package com.videoiot.controller;

import com.videoiot.common.ApiResponse;
import com.videoiot.common.BizException;
import com.videoiot.common.Db;
import com.videoiot.security.AuthContext;
import com.videoiot.service.AuditService;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/data")
public class DataController {
    private final Db db;
    private final AuditService audit;

    public DataController(Db db, AuditService audit) {
        this.db = db;
        this.audit = audit;
    }

    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("tags", db.query("SELECT * FROM data_tag ORDER BY id"));
        data.put("archives", db.query("SELECT a.*, d.name device_name FROM event_archive a LEFT JOIN device d ON d.id=a.device_id ORDER BY a.id DESC LIMIT 50"));
        data.put("recordCount", db.count("SELECT COUNT(*) FROM recording"));
        data.put("snapshotCount", db.count("SELECT COUNT(*) FROM snapshot"));
        data.put("archiveCount", db.count("SELECT COUNT(*) FROM event_archive"));
        data.put("storage", db.query("SELECT * FROM storage_node ORDER BY id"));
        data.put("backups", db.query("SELECT * FROM sys_backup ORDER BY id DESC LIMIT 10"));
        data.put("exports", db.query("SELECT * FROM sys_export_approval WHERE export_type IN ('RECORD','DATA','SNAPSHOT') ORDER BY id DESC LIMIT 10"));
        return ApiResponse.ok(data);
    }

    @PostMapping("/tags")
    public ApiResponse<Map<String, Object>> addTag(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        if (name.isEmpty()) throw new BizException("标签名称不能为空");
        long id = db.insert("INSERT INTO data_tag(name,color) VALUES(?,?)", name, body.getOrDefault("color", "#2563EB"));
        audit.log("数据管理", "新增标签", name, "创建数据标签");
        return ApiResponse.ok(db.one("SELECT * FROM data_tag WHERE id=?", id));
    }

    @DeleteMapping("/tags/{id}")
    public ApiResponse<Void> deleteTag(@PathVariable long id) {
        db.update("DELETE FROM data_tag WHERE id=?", id);
        audit.log("数据管理", "删除标签", String.valueOf(id), "删除数据标签");
        return ApiResponse.ok();
    }

    @PostMapping("/archive")
    public ApiResponse<Map<String, Object>> archive(@RequestBody Map<String, Object> body) {
        Long eventId = body.get("eventId") == null ? null : ((Number) body.get("eventId")).longValue();
        Map<String, Object> e = eventId == null ? null : db.one("SELECT * FROM alert_event WHERE id=?", eventId);
        String title = e == null ? String.valueOf(body.getOrDefault("title", "事件归档")) : String.valueOf(e.get("title"));
        long id = db.insert("INSERT INTO event_archive(event_id,archive_no,title,tags,device_id,storage_path,status,archived_by,archived_at) VALUES(?,?,?,?,?,?,?,?,NOW())",
                eventId, "ARC-" + System.currentTimeMillis(), title, body.getOrDefault("tags", ""),
                e == null ? body.get("deviceId") : e.get("device_id"),
                body.getOrDefault("storagePath", "/data/video-platform/archive/"), "ARCHIVED", AuthContext.username());
        audit.log("数据管理", "事件归档", title, "归档编号 " + id);
        return ApiResponse.ok(db.one("SELECT * FROM event_archive WHERE id=?", id));
    }

    @PostMapping("/backup")
    public ApiResponse<Map<String, Object>> backup(@RequestBody(required = false) Map<String, Object> body) {
        String type = body == null ? "CONFIG" : String.valueOf(body.getOrDefault("backupType", "CONFIG"));
        String name = "backup-" + type.toLowerCase() + "-" + System.currentTimeMillis();
        long id = db.insert("INSERT INTO sys_backup(name,backup_type,size_kb,path,status,operator) VALUES(?,?,?,?,?,?)",
                name, type, 1024 + new Random().nextInt(8000), "/data/video-platform/backup/" + name + ".tar.gz", "SUCCESS", AuthContext.username());
        audit.log("系统运维", "配置备份", name, "备份类型 " + type);
        return ApiResponse.ok(db.one("SELECT * FROM sys_backup WHERE id=?", id));
    }

    @PostMapping("/export")
    public ApiResponse<Map<String, Object>> export(@RequestBody Map<String, Object> body) {
        String title = String.valueOf(body.getOrDefault("title", "数据导出申请")).trim();
        if (title.isEmpty()) throw new BizException("导出标题不能为空");
        long id = db.insert("INSERT INTO sys_export_approval(title,export_type,biz_id,applicant_id,applicant,reason,scope,status) VALUES(?,?,?,?,?,?,?,?)",
                title, body.getOrDefault("exportType", "DATA"), body.get("bizId"), AuthContext.get().userId, AuthContext.username(),
                body.getOrDefault("reason", ""), body.getOrDefault("scope", "按筛选条件导出"), "PENDING");
        audit.log("数据管理", "申请数据导出", title, "进入审批流程");
        Map<String, Object> res = new HashMap<>();
        res.put("approvalId", id);
        return ApiResponse.ok(res);
    }
}
