package com.videoiot.controller;

import com.videoiot.common.ApiResponse;
import com.videoiot.common.BizException;
import com.videoiot.common.Db;
import com.videoiot.service.AuditService;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/enhance")
public class EnhanceController {
    private final Db db;
    private final AuditService audit;

    public EnhanceController(Db db, AuditService audit) {
        this.db = db;
        this.audit = audit;
    }

    @GetMapping("/algos")
    public ApiResponse<Map<String, Object>> algos() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("algos", db.query("SELECT a.*, (SELECT COUNT(*) FROM enhance_config c WHERE c.algo_id=a.id AND c.enabled=1) config_count FROM enhance_algo a ORDER BY a.sort"));
        data.put("configs", db.query("SELECT c.*, a.name algo_name, a.code algo_code, d.name device_name FROM enhance_config c JOIN enhance_algo a ON a.id=c.algo_id LEFT JOIN device d ON d.id=c.device_id ORDER BY c.id"));
        data.put("devices", db.query("SELECT id,name,code FROM device ORDER BY id"));
        data.put("principle", "所有增强算法仅作用于展示/分析副本，不覆盖、不修改原始视频证据");
        return ApiResponse.ok(data);
    }

    @PostMapping("/algos/{id}/toggle")
    public ApiResponse<Map<String, Object>> toggle(@PathVariable long id, @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> a = db.one("SELECT * FROM enhance_algo WHERE id=?", id);
        if (a == null) throw new BizException("算法不存在");
        int enabled = body != null && body.get("enabled") != null ? ((Number) body.get("enabled")).intValue() : (((Number) a.get("enabled")).intValue() == 1 ? 0 : 1);
        db.update("UPDATE enhance_algo SET enabled=? WHERE id=?", enabled, id);
        audit.log("图像增强", "算法启停", String.valueOf(a.get("name")), enabled == 1 ? "启用" : "停用");
        return ApiResponse.ok(db.one("SELECT * FROM enhance_algo WHERE id=?", id));
    }

    @PostMapping("/configs")
    public ApiResponse<Map<String, Object>> addConfig(@RequestBody Map<String, Object> body) {
        Object algoId = body.get("algoId");
        if (algoId == null) throw new BizException("请选择算法");
        long id = db.insert("INSERT INTO enhance_config(algo_id,device_id,time_range,scene,enabled) VALUES(?,?,?,?,?)",
                algoId, body.get("deviceId"), body.getOrDefault("timeRange", "ALL_DAY"),
                body.getOrDefault("scene", "ALL"), body.getOrDefault("enabled", 1));
        audit.log("图像增强", "新增算法配置", String.valueOf(algoId), "点位 " + body.get("deviceId"));
        return ApiResponse.ok(db.one("SELECT * FROM enhance_config WHERE id=?", id));
    }

    @PutMapping("/configs/{id}")
    public ApiResponse<Map<String, Object>> updateConfig(@PathVariable long id, @RequestBody Map<String, Object> body) {
        Map<String, Object> c = db.one("SELECT * FROM enhance_config WHERE id=?", id);
        if (c == null) throw new BizException("配置不存在");
        db.update("UPDATE enhance_config SET device_id=?, time_range=?, scene=?, enabled=? WHERE id=?",
                body.getOrDefault("deviceId", c.get("device_id")), body.getOrDefault("timeRange", c.get("time_range")),
                body.getOrDefault("scene", c.get("scene")), body.getOrDefault("enabled", c.get("enabled")), id);
        audit.log("图像增强", "修改算法配置", String.valueOf(id), "更新配置");
        return ApiResponse.ok(db.one("SELECT * FROM enhance_config WHERE id=?", id));
    }

    @DeleteMapping("/configs/{id}")
    public ApiResponse<Void> deleteConfig(@PathVariable long id) {
        db.update("DELETE FROM enhance_config WHERE id=?", id);
        audit.log("图像增强", "删除算法配置", String.valueOf(id), "删除配置");
        return ApiResponse.ok();
    }
}
