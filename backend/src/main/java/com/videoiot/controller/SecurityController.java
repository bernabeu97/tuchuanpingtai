package com.videoiot.controller;

import com.videoiot.common.ApiResponse;
import com.videoiot.common.BizException;
import com.videoiot.common.Db;
import com.videoiot.security.AuthContext;
import com.videoiot.security.TokenStore;
import com.videoiot.service.AuditService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/security")
public class SecurityController {
    private final Db db;
    private final AuditService audit;

    public SecurityController(Db db, AuditService audit) {
        this.db = db;
        this.audit = audit;
    }

    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("policy", db.one("SELECT * FROM sys_login_policy ORDER BY id LIMIT 1"));
        data.put("acl", db.query("SELECT r.id role_id, r.name role_name, r.code role_code, r.data_scope, COUNT(rm.menu_id) menu_count FROM sys_role r LEFT JOIN sys_role_menu rm ON rm.role_id=r.id GROUP BY r.id"));
        data.put("crypto", db.query("SELECT * FROM sys_config WHERE cfg_key LIKE 'crypto.%' OR cfg_key LIKE 'tls.%' OR cfg_key LIKE 'export.%' ORDER BY id"));
        data.put("loginStats", db.query("SELECT DATE_FORMAT(created_at,'%m-%d') d, COUNT(*) total, SUM(result='FAIL') fail FROM sys_audit_log WHERE action='登录' AND created_at>=DATE_SUB(NOW(), INTERVAL 7 DAY) GROUP BY d ORDER BY d"));
        data.put("recentFail", db.query("SELECT * FROM sys_audit_log WHERE action='登录' AND result='FAIL' ORDER BY id DESC LIMIT 10"));
        data.put("approvals", db.query("SELECT * FROM sys_export_approval ORDER BY id DESC LIMIT 10"));
        return ApiResponse.ok(data);
    }

    @PutMapping("/policy")
    public ApiResponse<Map<String, Object>> updatePolicy(@RequestBody Map<String, Object> body) {
        Map<String, Object> p = db.one("SELECT * FROM sys_login_policy ORDER BY id LIMIT 1");
        db.update("UPDATE sys_login_policy SET min_length=?, require_complex=?, max_retry=?, lock_minutes=?, session_timeout=?, audit_retention_days=?, updated_at=? WHERE id=?",
                body.getOrDefault("minLength", p.get("min_length")), body.getOrDefault("requireComplex", p.get("require_complex")),
                body.getOrDefault("maxRetry", p.get("max_retry")), body.getOrDefault("lockMinutes", p.get("lock_minutes")),
                body.getOrDefault("sessionTimeout", p.get("session_timeout")),
                body.getOrDefault("auditRetentionDays", p.get("audit_retention_days")), LocalDateTime.now(), p.get("id"));
        audit.log("安全机制", "修改登录策略", "登录策略", "更新密码复杂度与会话超时");
        return ApiResponse.ok(db.one("SELECT * FROM sys_login_policy ORDER BY id LIMIT 1"));
    }

    @PostMapping("/approval")
    public ApiResponse<Map<String, Object>> createApproval(@RequestBody Map<String, Object> body) {
        String title = String.valueOf(body.getOrDefault("title", "")).trim();
        if (title.isEmpty()) throw new BizException("申请标题不能为空");
        TokenStore.Session s = AuthContext.get();
        long id = db.insert("INSERT INTO sys_export_approval(title,export_type,biz_id,applicant_id,applicant,reason,scope,status) VALUES(?,?,?,?,?,?,?,?)",
                title, body.getOrDefault("exportType", "RECORD"), body.getOrDefault("bizId", null), s.userId, s.username,
                body.getOrDefault("reason", ""), body.getOrDefault("scope", ""), "PENDING");
        audit.log("安全机制", "发起导出审批", title, "导出类型 " + body.getOrDefault("exportType", "RECORD"));
        return ApiResponse.ok(db.one("SELECT * FROM sys_export_approval WHERE id=?", id));
    }

    @PostMapping("/approval/{id}/approve")
    public ApiResponse<Map<String, Object>> approve(@PathVariable long id, @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> a = db.one("SELECT * FROM sys_export_approval WHERE id=?", id);
        if (a == null) throw new BizException("审批单不存在");
        if (!"PENDING".equals(a.get("status"))) throw new BizException("审批单已处理");
        String remark = body == null ? "" : String.valueOf(body.getOrDefault("remark", ""));
        db.update("UPDATE sys_export_approval SET status='APPROVED', approver=?, approve_remark=?, approved_at=? WHERE id=?",
                AuthContext.username(), remark, LocalDateTime.now(), id);
        audit.log("安全机制", "审批通过", String.valueOf(a.get("title")), remark);
        return ApiResponse.ok(db.one("SELECT * FROM sys_export_approval WHERE id=?", id));
    }

    @PostMapping("/approval/{id}/reject")
    public ApiResponse<Map<String, Object>> reject(@PathVariable long id, @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> a = db.one("SELECT * FROM sys_export_approval WHERE id=?", id);
        if (a == null) throw new BizException("审批单不存在");
        if (!"PENDING".equals(a.get("status"))) throw new BizException("审批单已处理");
        String remark = body == null ? "" : String.valueOf(body.getOrDefault("remark", ""));
        db.update("UPDATE sys_export_approval SET status='REJECTED', approver=?, approve_remark=?, approved_at=? WHERE id=?",
                AuthContext.username(), remark, LocalDateTime.now(), id);
        audit.log("安全机制", "审批驳回", String.valueOf(a.get("title")), remark);
        return ApiResponse.ok(db.one("SELECT * FROM sys_export_approval WHERE id=?", id));
    }
}
