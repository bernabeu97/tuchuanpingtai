package com.videoiot.controller;

import com.videoiot.common.ApiResponse;
import com.videoiot.common.BizException;
import com.videoiot.common.Db;
import com.videoiot.security.AuthContext;
import com.videoiot.service.AuditService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/user")
public class UserController {
    private final Db db;
    private final AuditService audit;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public UserController(Db db, AuditService audit) {
        this.db = db;
        this.audit = audit;
    }

    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("orgs", db.query("SELECT o.*, (SELECT COUNT(*) FROM sys_user u WHERE u.org_id=o.id) user_count FROM sys_org o ORDER BY o.sort, o.id"));
        data.put("roles", db.query("SELECT r.*, (SELECT COUNT(*) FROM sys_user u WHERE u.role_id=r.id) user_count FROM sys_role r ORDER BY r.id"));
        data.put("users", db.query("SELECT u.id,u.username,u.nickname,u.org_id,u.role_id,u.phone,u.email,u.status,u.last_login_at,u.last_login_ip,o.name org_name,r.name role_name,r.code role_code FROM sys_user u LEFT JOIN sys_org o ON o.id=u.org_id LEFT JOIN sys_role r ON r.id=u.role_id ORDER BY u.id"));
        data.put("menus", db.query("SELECT * FROM sys_menu ORDER BY sort,id"));
        data.put("roleMenus", db.query("SELECT role_id, menu_id FROM sys_role_menu"));
        data.put("roleOrgs", db.query("SELECT role_id, org_id FROM sys_role_org"));
        data.put("policy", db.one("SELECT * FROM sys_login_policy ORDER BY id LIMIT 1"));
        data.put("approvals", db.query("SELECT * FROM sys_export_approval ORDER BY id DESC LIMIT 20"));
        data.put("auditSummary", db.query("SELECT module, COUNT(*) count FROM sys_audit_log GROUP BY module ORDER BY count DESC"));
        return ApiResponse.ok(data);
    }

    @PostMapping("/orgs")
    public ApiResponse<Map<String, Object>> addOrg(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        if (name.isEmpty()) throw new BizException("组织名称不能为空");
        long id = db.insert("INSERT INTO sys_org(parent_id,name,code,leader,sort,status) VALUES(?,?,?,?,?,1)",
                body.getOrDefault("parentId", 0), name, body.getOrDefault("code", "ORG" + System.currentTimeMillis()),
                body.getOrDefault("leader", ""), body.getOrDefault("sort", 10));
        audit.log("用户权限管理", "新增组织", name, "创建组织");
        return ApiResponse.ok(db.one("SELECT * FROM sys_org WHERE id=?", id));
    }

    @PutMapping("/orgs/{id}")
    public ApiResponse<Map<String, Object>> updateOrg(@PathVariable long id, @RequestBody Map<String, Object> body) {
        Map<String, Object> o = db.one("SELECT * FROM sys_org WHERE id=?", id);
        if (o == null) throw new BizException("组织不存在");
        db.update("UPDATE sys_org SET name=?, code=?, leader=?, sort=? WHERE id=?",
                body.getOrDefault("name", o.get("name")), body.getOrDefault("code", o.get("code")),
                body.getOrDefault("leader", o.get("leader")), body.getOrDefault("sort", o.get("sort")), id);
        audit.log("用户权限管理", "修改组织", String.valueOf(o.get("name")), "更新组织");
        return ApiResponse.ok(db.one("SELECT * FROM sys_org WHERE id=?", id));
    }

    @DeleteMapping("/orgs/{id}")
    public ApiResponse<Void> deleteOrg(@PathVariable long id) {
        if (db.count("SELECT COUNT(*) FROM sys_user WHERE org_id=?", id) > 0) throw new BizException("组织下仍有用户，无法删除");
        if (db.count("SELECT COUNT(*) FROM sys_org WHERE parent_id=?", id) > 0) throw new BizException("存在子组织，无法删除");
        db.update("DELETE FROM sys_org WHERE id=?", id);
        audit.log("用户权限管理", "删除组织", String.valueOf(id), "删除组织");
        return ApiResponse.ok();
    }

    @PostMapping("/roles")
    public ApiResponse<Map<String, Object>> addRole(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        String code = String.valueOf(body.getOrDefault("code", "")).trim();
        if (name.isEmpty() || code.isEmpty()) throw new BizException("角色名称和编码不能为空");
        if (db.count("SELECT COUNT(*) FROM sys_role WHERE code=?", code) > 0) throw new BizException("角色编码已存在");
        long id = db.insert("INSERT INTO sys_role(name,code,data_scope,remark,status) VALUES(?,?,?,?,1)",
                name, code, body.getOrDefault("dataScope", "ALL"), body.getOrDefault("remark", ""));
        audit.log("用户权限管理", "新增角色", name, "编码 " + code);
        return ApiResponse.ok(db.one("SELECT * FROM sys_role WHERE id=?", id));
    }

    @PutMapping("/roles/{id}")
    public ApiResponse<Map<String, Object>> updateRole(@PathVariable long id, @RequestBody Map<String, Object> body) {
        Map<String, Object> r = db.one("SELECT * FROM sys_role WHERE id=?", id);
        if (r == null) throw new BizException("角色不存在");
        db.update("UPDATE sys_role SET name=?, data_scope=?, remark=? WHERE id=?",
                body.getOrDefault("name", r.get("name")), body.getOrDefault("dataScope", r.get("data_scope")),
                body.getOrDefault("remark", r.get("remark")), id);
        audit.log("用户权限管理", "修改角色", String.valueOf(r.get("name")), "更新角色");
        return ApiResponse.ok(db.one("SELECT * FROM sys_role WHERE id=?", id));
    }

    @DeleteMapping("/roles/{id}")
    public ApiResponse<Void> deleteRole(@PathVariable long id) {
        if (db.count("SELECT COUNT(*) FROM sys_user WHERE role_id=?", id) > 0) throw new BizException("角色下仍有用户，无法删除");
        db.update("DELETE FROM sys_role_menu WHERE role_id=?", id);
        db.update("DELETE FROM sys_role_org WHERE role_id=?", id);
        db.update("DELETE FROM sys_role WHERE id=?", id);
        audit.log("用户权限管理", "删除角色", String.valueOf(id), "删除角色");
        return ApiResponse.ok();
    }

    @PostMapping("/roles/{id}/menus")
    public ApiResponse<Map<String, Object>> assignMenus(@PathVariable long id, @RequestBody Map<String, Object> body) {
        List<?> menuIds = (List<?>) body.getOrDefault("menuIds", List.of());
        db.update("DELETE FROM sys_role_menu WHERE role_id=?", id);
        for (Object mid : menuIds) {
            db.update("INSERT INTO sys_role_menu(role_id,menu_id) VALUES(?,?)", id, ((Number) mid).longValue());
        }
        audit.log("用户权限管理", "配置菜单权限", String.valueOf(id), "菜单数 " + menuIds.size());
        Map<String, Object> res = new HashMap<>();
        res.put("ok", true);
        return ApiResponse.ok(res);
    }

    @PostMapping("/roles/{id}/orgs")
    public ApiResponse<Map<String, Object>> assignOrgs(@PathVariable long id, @RequestBody Map<String, Object> body) {
        List<?> orgIds = (List<?>) body.getOrDefault("orgIds", List.of());
        db.update("DELETE FROM sys_role_org WHERE role_id=?", id);
        for (Object oid : orgIds) {
            db.update("INSERT INTO sys_role_org(role_id,org_id) VALUES(?,?)", id, ((Number) oid).longValue());
        }
        audit.log("用户权限管理", "配置数据权限", String.valueOf(id), "组织数 " + orgIds.size());
        Map<String, Object> res = new HashMap<>();
        res.put("ok", true);
        return ApiResponse.ok(res);
    }

    @PostMapping("/users")
    public ApiResponse<Map<String, Object>> addUser(@RequestBody Map<String, Object> body) {
        String username = String.valueOf(body.getOrDefault("username", "")).trim();
        String password = String.valueOf(body.getOrDefault("password", "")).trim();
        if (username.isEmpty()) throw new BizException("账号不能为空");
        if (password.length() < 8) throw new BizException("密码长度不得少于 8 位");
        if (db.count("SELECT COUNT(*) FROM sys_user WHERE username=?", username) > 0) throw new BizException("账号已存在");
        long id = db.insert("INSERT INTO sys_user(username,password_hash,nickname,org_id,role_id,phone,email,status,pwd_updated_at) VALUES(?,?,?,?,?,?,?,1,NOW())",
                username, encoder.encode(password), body.getOrDefault("nickname", username),
                body.getOrDefault("orgId", 1), body.getOrDefault("roleId", 2), body.getOrDefault("phone", ""), body.getOrDefault("email", ""));
        audit.log("用户权限管理", "新增账号", username, "分配角色 " + body.getOrDefault("roleId", 2));
        return ApiResponse.ok(db.one("SELECT id,username,nickname,org_id,role_id,status FROM sys_user WHERE id=?", id));
    }

    @PutMapping("/users/{id}")
    public ApiResponse<Map<String, Object>> updateUser(@PathVariable long id, @RequestBody Map<String, Object> body) {
        Map<String, Object> u = db.one("SELECT * FROM sys_user WHERE id=?", id);
        if (u == null) throw new BizException("用户不存在");
        db.update("UPDATE sys_user SET nickname=?, org_id=?, role_id=?, phone=?, email=?, status=? WHERE id=?",
                body.getOrDefault("nickname", u.get("nickname")), body.getOrDefault("orgId", u.get("org_id")),
                body.getOrDefault("roleId", u.get("role_id")), body.getOrDefault("phone", u.get("phone")),
                body.getOrDefault("email", u.get("email")), body.getOrDefault("status", u.get("status")), id);
        if (body.get("password") != null && !String.valueOf(body.get("password")).isBlank()) {
            String pwd = String.valueOf(body.get("password"));
            if (pwd.length() < 8) throw new BizException("密码长度不得少于 8 位");
            db.update("UPDATE sys_user SET password_hash=?, pwd_updated_at=NOW() WHERE id=?", encoder.encode(pwd), id);
        }
        audit.log("用户权限管理", "修改账号", String.valueOf(u.get("username")), "更新账号信息");
        return ApiResponse.ok(db.one("SELECT id,username,nickname,org_id,role_id,status FROM sys_user WHERE id=?", id));
    }

    @PostMapping("/users/{id}/reset-password")
    public ApiResponse<Map<String, Object>> resetPwd(@PathVariable long id, @RequestBody Map<String, Object> body) {
        String pwd = String.valueOf(body.getOrDefault("password", "")).trim();
        if (pwd.length() < 8) throw new BizException("密码长度不得少于 8 位");
        db.update("UPDATE sys_user SET password_hash=?, pwd_updated_at=NOW() WHERE id=?", encoder.encode(pwd), id);
        audit.log("用户权限管理", "重置密码", String.valueOf(id), "管理员重置密码");
        Map<String, Object> res = new HashMap<>();
        res.put("ok", true);
        return ApiResponse.ok(res);
    }

    @DeleteMapping("/users/{id}")
    public ApiResponse<Void> deleteUser(@PathVariable long id) {
        Map<String, Object> u = db.one("SELECT * FROM sys_user WHERE id=?", id);
        if (u == null) throw new BizException("用户不存在");
        if ("admin".equals(u.get("username"))) throw new BizException("内置管理员不可删除");
        db.update("DELETE FROM sys_user WHERE id=?", id);
        audit.log("用户权限管理", "删除账号", String.valueOf(u.get("username")), "删除账号");
        return ApiResponse.ok();
    }

    @PutMapping("/policy")
    public ApiResponse<Map<String, Object>> updatePolicy(@RequestBody Map<String, Object> body) {
        Map<String, Object> p = db.one("SELECT * FROM sys_login_policy ORDER BY id LIMIT 1");
        db.update("UPDATE sys_login_policy SET min_length=?, require_complex=?, max_retry=?, lock_minutes=?, session_timeout=?, audit_retention_days=?, updated_at=NOW() WHERE id=?",
                body.getOrDefault("minLength", p.get("min_length")), body.getOrDefault("requireComplex", p.get("require_complex")),
                body.getOrDefault("maxRetry", p.get("max_retry")), body.getOrDefault("lockMinutes", p.get("lock_minutes")),
                body.getOrDefault("sessionTimeout", p.get("session_timeout")),
                body.getOrDefault("auditRetentionDays", p.get("audit_retention_days")), p.get("id"));
        audit.log("用户权限管理", "修改登录策略", "登录策略", "更新安全策略");
        return ApiResponse.ok(db.one("SELECT * FROM sys_login_policy ORDER BY id LIMIT 1"));
    }

    @GetMapping("/audit")
    public ApiResponse<Map<String, Object>> audit(@RequestParam(required = false) String module,
                                                  @RequestParam(required = false) String username,
                                                  @RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (module != null && !module.isBlank() && !"ALL".equals(module)) { where.append(" AND module=?"); args.add(module); }
        if (username != null && !username.isBlank()) { where.append(" AND username LIKE ?"); args.add("%" + username + "%"); }
        long total = db.count("SELECT COUNT(*) FROM sys_audit_log" + where, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(size); pageArgs.add((page - 1) * size);
        Map<String, Object> data = new HashMap<>();
        data.put("total", total);
        data.put("rows", db.query("SELECT * FROM sys_audit_log" + where + " ORDER BY id DESC LIMIT ? OFFSET ?", pageArgs.toArray()));
        return ApiResponse.ok(data);
    }
}
