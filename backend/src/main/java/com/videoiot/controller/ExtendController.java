package com.videoiot.controller;

import com.videoiot.common.ApiResponse;
import com.videoiot.common.BizException;
import com.videoiot.common.Db;
import com.videoiot.service.AuditService;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/extend")
public class ExtendController {
    private final Db db;
    private final AuditService audit;

    public ExtendController(Db db, AuditService audit) {
        this.db = db;
        this.audit = audit;
    }

    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("groups", db.query("SELECT g.*, (SELECT COUNT(*) FROM device d WHERE d.group_id=g.id) device_count FROM device_group g ORDER BY g.id"));
        data.put("storage", db.query("SELECT * FROM storage_node ORDER BY id"));
        data.put("roles", db.query("SELECT r.*, (SELECT COUNT(*) FROM sys_role_menu rm WHERE rm.role_id=r.id) menu_count FROM sys_role r ORDER BY r.id"));
        data.put("protocolStats", db.query("SELECT protocol name, COUNT(*) value FROM device GROUP BY protocol"));
        data.put("storageTotal", db.one("SELECT SUM(total_tb) total, SUM(used_tb) used FROM storage_node"));
        data.put("templates", db.query("SELECT * FROM sys_config WHERE cfg_key LIKE 'extend.%' ORDER BY id"));
        return ApiResponse.ok(data);
    }

    @PostMapping("/groups")
    public ApiResponse<Map<String, Object>> addGroup(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        if (name.isEmpty()) throw new BizException("分组名称不能为空");
        long id = db.insert("INSERT INTO device_group(name,parent_id,remark) VALUES(?,?,?)", name, body.getOrDefault("parentId", 0), body.getOrDefault("remark", ""));
        audit.log("扩展能力", "新增点位分组", name, "扩容分组");
        return ApiResponse.ok(db.one("SELECT * FROM device_group WHERE id=?", id));
    }

    @PostMapping("/storage")
    public ApiResponse<Map<String, Object>> addStorage(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        if (name.isEmpty()) throw new BizException("存储节点名称不能为空");
        long id = db.insert("INSERT INTO storage_node(name,node_type,total_tb,used_tb,status,path) VALUES(?,?,?,?,?,?)",
                name, body.getOrDefault("nodeType", "CENTER"), body.getOrDefault("totalTb", 100), body.getOrDefault("usedTb", 0),
                body.getOrDefault("status", "ONLINE"), body.getOrDefault("path", "/data/video-platform/storage"));
        audit.log("扩展能力", "扩容存储节点", name, "新增存储节点");
        return ApiResponse.ok(db.one("SELECT * FROM storage_node WHERE id=?", id));
    }

    @PutMapping("/storage/{id}")
    public ApiResponse<Map<String, Object>> updateStorage(@PathVariable long id, @RequestBody Map<String, Object> body) {
        Map<String, Object> s = db.one("SELECT * FROM storage_node WHERE id=?", id);
        if (s == null) throw new BizException("存储节点不存在");
        db.update("UPDATE storage_node SET name=?,node_type=?,total_tb=?,used_tb=?,status=?,path=?,updated_at=NOW() WHERE id=?",
                body.getOrDefault("name", s.get("name")), body.getOrDefault("nodeType", s.get("node_type")),
                body.getOrDefault("totalTb", s.get("total_tb")), body.getOrDefault("usedTb", s.get("used_tb")),
                body.getOrDefault("status", s.get("status")), body.getOrDefault("path", s.get("path")), id);
        audit.log("扩展能力", "调整存储节点", String.valueOf(s.get("name")), "更新容量");
        return ApiResponse.ok(db.one("SELECT * FROM storage_node WHERE id=?", id));
    }

    @GetMapping("/templates")
    public ApiResponse<List<Map<String, Object>>> templates() {
        return ApiResponse.ok(db.query("SELECT * FROM sys_config WHERE cfg_key LIKE 'extend.%' ORDER BY id"));
    }
}
