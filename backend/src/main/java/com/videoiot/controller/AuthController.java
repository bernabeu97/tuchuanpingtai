package com.videoiot.controller;

import com.videoiot.common.ApiResponse;
import com.videoiot.common.BizException;
import com.videoiot.common.Db;
import com.videoiot.security.AuthContext;
import com.videoiot.security.TokenStore;
import com.videoiot.service.AuditService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final Db db;
    private final TokenStore tokenStore;
    private final AuditService audit;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final Map<String, String> captchas = new ConcurrentHashMap<>();
    private final Map<String, Integer> retryMap = new ConcurrentHashMap<>();
    private final Map<String, Long> lockMap = new ConcurrentHashMap<>();

    public AuthController(Db db, TokenStore tokenStore, AuditService audit) {
        this.db = db;
        this.tokenStore = tokenStore;
        this.audit = audit;
    }

    @GetMapping("/captcha")
    public ApiResponse<Map<String, Object>> captcha() {
        String code = "";
        Random r = new Random();
        for (int i = 0; i < 4; i++) code += r.nextInt(10);
        String key = UUID.randomUUID().toString().replace("-", "");
        captchas.put(key, code);
        Map<String, Object> data = new HashMap<>();
        data.put("captchaKey", key);
        data.put("captchaText", code);
        return ApiResponse.ok(data);
    }

    @PostMapping("/login")
    public ApiResponse<Map<String, Object>> login(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        String username = str(body.get("username"));
        String password = str(body.get("password"));
        String captchaKey = str(body.get("captchaKey"));
        String captchaCode = str(body.get("captchaCode"));
        String ip = req.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank()) ip = req.getRemoteAddr();

        if (username.isBlank() || password.isBlank()) throw new BizException("请输入账号和密码");
        if (captchaKey.isBlank() || captchaCode.isBlank()) throw new BizException("请输入验证码");
        String expect = captchas.remove(captchaKey);
        if (expect == null || !expect.equals(captchaCode.trim())) throw new BizException("验证码错误或已过期");

        Map<String, Object> policy = db.one("SELECT * FROM sys_login_policy ORDER BY id LIMIT 1");
        int maxRetry = policy == null ? 5 : ((Number) policy.get("max_retry")).intValue();
        int lockMinutes = policy == null ? 15 : ((Number) policy.get("lock_minutes")).intValue();

        Long lockUntil = lockMap.get(username);
        if (lockUntil != null && lockUntil > System.currentTimeMillis()) {
            audit.logAs(null, username, "安全机制", "登录", username, "账号锁定中", "FAIL");
            throw new BizException("账号已锁定，请稍后再试");
        }

        Map<String, Object> user = db.one("SELECT * FROM sys_user WHERE username=?", username);
        if (user == null) {
            audit.logAs(null, username, "安全机制", "登录", username, "账号不存在", "FAIL");
            throw new BizException("账号或密码错误");
        }
        if (((Number) user.get("status")).intValue() != 1) throw new BizException("账号已停用");
        String hash = String.valueOf(user.get("password_hash"));
        if (!encoder.matches(password, hash)) {
            int c = retryMap.merge(username, 1, Integer::sum);
            if (c >= maxRetry) {
                lockMap.put(username, System.currentTimeMillis() + lockMinutes * 60_000L);
                retryMap.remove(username);
                audit.logAs(((Number) user.get("id")).longValue(), username, "安全机制", "登录", username, "连续失败锁定", "FAIL");
                throw new BizException("密码错误次数过多，账号已锁定 " + lockMinutes + " 分钟");
            }
            audit.logAs(((Number) user.get("id")).longValue(), username, "安全机制", "登录", username, "密码错误", "FAIL");
            throw new BizException("账号或密码错误");
        }
        retryMap.remove(username);
        Map<String, Object> role = db.one("SELECT * FROM sys_role WHERE id=?", user.get("role_id"));
        String roleCode = role == null ? "USER" : String.valueOf(role.get("code"));
        int timeout = policy == null ? 30 : ((Number) policy.get("session_timeout")).intValue();
        String token = tokenStore.create(((Number) user.get("id")).longValue(), username,
                String.valueOf(user.get("nickname")), ((Number) user.get("role_id")).longValue(), roleCode,
                user.get("org_id") == null ? 0L : ((Number) user.get("org_id")).longValue(), timeout);
        db.update("UPDATE sys_user SET last_login_at=?, last_login_ip=? WHERE id=?", LocalDateTime.now(), ip, user.get("id"));
        audit.logAs(((Number) user.get("id")).longValue(), username, "安全机制", "登录", username, "登录成功", "SUCCESS");

        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("username", username);
        data.put("nickname", user.get("nickname"));
        data.put("roleCode", roleCode);
        data.put("roleName", role == null ? "" : role.get("name"));
        data.put("orgId", user.get("org_id"));
        data.put("menus", menuTree(((Number) user.get("role_id")).longValue()));
        return ApiResponse.ok(data);
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@RequestHeader(value = "Authorization", required = false) String auth) {
        if (auth != null && auth.startsWith("Bearer ")) {
            tokenStore.remove(auth.substring(7));
        }
        audit.log("安全机制", "退出", AuthContext.username(), "退出登录");
        return ApiResponse.ok();
    }

    @GetMapping("/me")
    public ApiResponse<Map<String, Object>> me() {
        TokenStore.Session s = AuthContext.get();
        Map<String, Object> u = db.one("SELECT u.*, o.name org_name, r.name role_name, r.code role_code FROM sys_user u LEFT JOIN sys_org o ON o.id=u.org_id LEFT JOIN sys_role r ON r.id=u.role_id WHERE u.id=?", s.userId);
        Map<String, Object> data = new HashMap<>();
        data.put("userId", s.userId);
        data.put("username", s.username);
        data.put("nickname", s.nickname);
        data.put("roleCode", s.roleCode);
        data.put("roleName", u == null ? "" : u.get("role_name"));
        data.put("orgId", s.orgId);
        data.put("orgName", u == null ? "" : u.get("org_name"));
        data.put("phone", u == null ? "" : u.get("phone"));
        data.put("email", u == null ? "" : u.get("email"));
        data.put("last_login_at", u == null ? null : u.get("last_login_at"));
        data.put("menus", menuTree(s.roleId));
        return ApiResponse.ok(data);
    }

    @PutMapping("/profile")
    public ApiResponse<Map<String, Object>> updateProfile(@RequestBody Map<String, Object> body) {
        TokenStore.Session s = AuthContext.get();
        Map<String, Object> u = db.one("SELECT * FROM sys_user WHERE id=?", s.userId);
        if (u == null) throw new BizException("用户不存在");
        db.update("UPDATE sys_user SET nickname=?, phone=?, email=? WHERE id=?",
                body.getOrDefault("nickname", u.get("nickname")),
                body.getOrDefault("phone", u.get("phone")),
                body.getOrDefault("email", u.get("email")), s.userId);
        audit.log("用户中心", "修改个人资料", s.username, "更新姓名/手机/邮箱");
        Map<String, Object> res = new HashMap<>();
        res.put("ok", true);
        return ApiResponse.ok(res);
    }

    @PostMapping("/password")
    public ApiResponse<Map<String, Object>> changePassword(@RequestBody Map<String, Object> body) {
        TokenStore.Session s = AuthContext.get();
        String oldPwd = str(body.get("oldPassword"));
        String newPwd = str(body.get("newPassword"));
        if (oldPwd.isBlank() || newPwd.isBlank()) throw new BizException("请填写原密码与新密码");
        Map<String, Object> policy = db.one("SELECT * FROM sys_login_policy ORDER BY id LIMIT 1");
        int minLen = policy == null ? 8 : ((Number) policy.get("min_length")).intValue();
        if (newPwd.length() < minLen) throw new BizException("新密码长度不得少于 " + minLen + " 位");
        Map<String, Object> u = db.one("SELECT * FROM sys_user WHERE id=?", s.userId);
        if (u == null) throw new BizException("用户不存在");
        if (!encoder.matches(oldPwd, String.valueOf(u.get("password_hash")))) throw new BizException("原密码不正确");
        db.update("UPDATE sys_user SET password_hash=?, pwd_updated_at=? WHERE id=?", encoder.encode(newPwd), LocalDateTime.now(), s.userId);
        tokenStore.removeByUser(s.userId);
        audit.log("用户中心", "修改密码", s.username, "用户自助修改登录密码");
        Map<String, Object> res = new HashMap<>();
        res.put("ok", true);
        return ApiResponse.ok(res);
    }

    public List<Map<String, Object>> menuTree(long roleId) {
        List<Map<String, Object>> menus = db.query(
                "SELECT m.* FROM sys_menu m JOIN sys_role_menu rm ON rm.menu_id=m.id WHERE rm.role_id=? ORDER BY m.sort,m.id", roleId);
        List<Map<String, Object>> roots = new ArrayList<>();
        Map<Long, Map<String, Object>> map = new HashMap<>();
        for (Map<String, Object> m : menus) {
            m.put("children", new ArrayList<Map<String, Object>>());
            map.put(((Number) m.get("id")).longValue(), m);
        }
        for (Map<String, Object> m : menus) {
            long pid = ((Number) m.get("parent_id")).longValue();
            Map<String, Object> parent = map.get(pid);
            if (parent != null) ((List<Map<String, Object>>) parent.get("children")).add(m);
            else roots.add(m);
        }
        return roots;
    }

    private String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }
}
