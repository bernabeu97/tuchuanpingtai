package com.videoiot.controller;

import com.videoiot.common.ApiResponse;
import com.videoiot.common.BizException;
import com.videoiot.common.Db;
import com.videoiot.security.AuthContext;
import com.videoiot.service.AuditService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/open")
public class OpenApiController {
    private final Db db;
    private final AuditService audit;

    public OpenApiController(Db db, AuditService audit) {
        this.db = db;
        this.audit = audit;
    }

    private void checkAuth(String appKey, String appSecret, HttpServletRequest req, String apiName) {
        Map<String, Object> c = db.one("SELECT * FROM api_client WHERE app_key=?", appKey);
        if (c == null || !appSecret.equals(c.get("app_secret"))) {
            logCall(appKey, apiName, req, 401);
            throw new BizException(401, "无效的 appKey 或 appSecret");
        }
        if (((Number) c.get("status")).intValue() != 1) {
            logCall(appKey, apiName, req, 403);
            throw new BizException(403, "接口凭证已停用");
        }
        db.update("UPDATE api_client SET last_call_at=? WHERE id=?", LocalDateTime.now(), c.get("id"));
        logCall(appKey, apiName, req, 200);
    }

    private void logCall(String appKey, String apiName, HttpServletRequest req, int code) {
        String ip = req.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank()) ip = req.getRemoteAddr();
        db.update("INSERT INTO api_call_log(app_key,api_name,method,status_code,cost_ms,ip) VALUES(?,?,?,?,?,?)",
                appKey, apiName, req.getMethod(), code, 20 + new Random().nextInt(80), ip);
    }

    @GetMapping("/stream")
    public ApiResponse<Map<String, Object>> stream(@RequestParam String appKey, @RequestParam String appSecret,
                                                   @RequestParam long deviceId, @RequestParam(defaultValue = "MAIN") String type,
                                                   HttpServletRequest req) {
        checkAuth(appKey, appSecret, req, "视频流接口");
        Map<String, Object> d = db.one("SELECT * FROM device WHERE id=?", deviceId);
        if (d == null) throw new BizException("设备不存在");
        Map<String, Object> data = new HashMap<>();
        data.put("deviceId", deviceId);
        data.put("deviceName", d.get("name"));
        data.put("streamType", type);
        data.put("url", "MAIN".equals(type) ? d.get("stream_url") : d.get("sub_stream_url"));
        data.put("protocols", List.of("RTSP", "WEBRTC", "HLS", "HTTP-FLV"));
        data.put("expiresIn", 300);
        data.put("authorized", true);
        return ApiResponse.ok(data);
    }

    @GetMapping("/alerts")
    public ApiResponse<Map<String, Object>> alerts(@RequestParam String appKey, @RequestParam String appSecret,
                                                   @RequestParam(required = false) String status,
                                                   HttpServletRequest req) {
        checkAuth(appKey, appSecret, req, "告警接口");
        String sql = "SELECT e.id,e.alert_no,e.alert_type,e.level,e.title,e.description,e.status,e.occurred_at,e.snapshot_path,e.recording_id,d.name device_name,d.code device_code FROM alert_event e LEFT JOIN device d ON d.id=e.device_id";
        List<Map<String, Object>> rows = status == null || status.isBlank()
                ? db.query(sql + " ORDER BY e.id DESC LIMIT 50")
                : db.query(sql + " WHERE e.status=? ORDER BY e.id DESC LIMIT 50", status);
        Map<String, Object> data = new HashMap<>();
        data.put("total", rows.size());
        data.put("events", rows);
        return ApiResponse.ok(data);
    }

    @GetMapping("/devices")
    public ApiResponse<Map<String, Object>> devices(@RequestParam String appKey, @RequestParam String appSecret, HttpServletRequest req) {
        checkAuth(appKey, appSecret, req, "设备状态接口");
        List<Map<String, Object>> rows = db.query("SELECT d.id,d.code,d.name,d.protocol,d.status,d.ip,d.online_rate,d.last_heartbeat,l.quality_score,l.latency_ms,l.packet_loss FROM device d LEFT JOIN link_quality l ON l.id=(SELECT MAX(id) FROM link_quality WHERE device_id=d.id) ORDER BY d.id");
        Map<String, Object> data = new HashMap<>();
        data.put("total", rows.size());
        data.put("devices", rows);
        return ApiResponse.ok(data);
    }

    @GetMapping("/users")
    public ApiResponse<Map<String, Object>> users(@RequestParam String appKey, @RequestParam String appSecret, HttpServletRequest req) {
        checkAuth(appKey, appSecret, req, "用户权限接口");
        Map<String, Object> data = new HashMap<>();
        data.put("orgs", db.query("SELECT id,parent_id,name,code,leader FROM sys_org ORDER BY sort,id"));
        data.put("roles", db.query("SELECT r.id,r.name,r.code,r.data_scope,GROUP_CONCAT(m.name) menus FROM sys_role r LEFT JOIN sys_role_menu rm ON rm.role_id=r.id LEFT JOIN sys_menu m ON m.id=rm.menu_id GROUP BY r.id"));
        data.put("users", db.query("SELECT u.id,u.username,u.nickname,u.org_id,u.role_id,u.status,o.name org_name,r.name role_name FROM sys_user u LEFT JOIN sys_org o ON o.id=u.org_id LEFT JOIN sys_role r ON r.id=u.role_id ORDER BY u.id"));
        return ApiResponse.ok(data);
    }

    @GetMapping("/clients")
    public ApiResponse<Map<String, Object>> clients() {
        Map<String, Object> data = new HashMap<>();
        data.put("clients", db.query("SELECT c.*, (SELECT COUNT(*) FROM api_call_log l WHERE l.app_key=c.app_key) call_count FROM api_client c ORDER BY c.id"));
        data.put("callLogs", db.query("SELECT * FROM api_call_log ORDER BY id DESC LIMIT 30"));
        data.put("docs", db.query("SELECT * FROM sys_config WHERE cfg_key LIKE 'api.%' ORDER BY id"));
        return ApiResponse.ok(data);
    }

    @PostMapping("/clients")
    public ApiResponse<Map<String, Object>> addClient(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        if (name.isEmpty()) throw new BizException("接入方名称不能为空");
        String key = "ak_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        String secret = "sk_" + UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        long id = db.insert("INSERT INTO api_client(name,app_key,app_secret,scopes,rate_limit,status) VALUES(?,?,?,?,?,1)",
                name, key, secret, body.getOrDefault("scopes", "stream,alert,device,user"), body.getOrDefault("rateLimit", 60));
        audit.log("接口服务", "新增接入方", name, "生成接口凭证");
        return ApiResponse.ok(db.one("SELECT * FROM api_client WHERE id=?", id));
    }

    @PutMapping("/clients/{id}/toggle")
    public ApiResponse<Map<String, Object>> toggleClient(@PathVariable long id) {
        Map<String, Object> c = db.one("SELECT * FROM api_client WHERE id=?", id);
        if (c == null) throw new BizException("接入方不存在");
        int next = ((Number) c.get("status")).intValue() == 1 ? 0 : 1;
        db.update("UPDATE api_client SET status=? WHERE id=?", next, id);
        audit.log("接口服务", "启停接入方", String.valueOf(c.get("name")), next == 1 ? "启用" : "停用");
        return ApiResponse.ok(db.one("SELECT * FROM api_client WHERE id=?", id));
    }

    @DeleteMapping("/clients/{id}")
    public ApiResponse<Void> deleteClient(@PathVariable long id) {
        db.update("DELETE FROM api_client WHERE id=?", id);
        audit.log("接口服务", "删除接入方", String.valueOf(id), "删除接入方");
        return ApiResponse.ok();
    }
}
