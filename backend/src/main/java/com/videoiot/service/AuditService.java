package com.videoiot.service;

import com.videoiot.common.Db;
import com.videoiot.security.AuthContext;
import com.videoiot.security.TokenStore;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;

@Service
public class AuditService {
    private final Db db;

    public AuditService(Db db) {
        this.db = db;
    }

    public void log(String module, String action, String target, String detail) {
        log(module, action, target, detail, "SUCCESS");
    }

    public void log(String module, String action, String target, String detail, String result) {
        TokenStore.Session s = AuthContext.get();
        String ip = "";
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                HttpServletRequest req = attrs.getRequest();
                ip = req.getHeader("X-Forwarded-For");
                if (ip == null || ip.isBlank()) ip = req.getRemoteAddr();
            }
        } catch (Exception ignored) {}
        db.update("INSERT INTO sys_audit_log(user_id,username,module,action,target,detail,ip,result,created_at) VALUES(?,?,?,?,?,?,?,?,?)",
                s == null ? null : s.userId, s == null ? "anonymous" : s.username, module, action,
                cut(target, 200), cut(detail, 1000), cut(ip, 64), result, LocalDateTime.now());
    }

    public void logAs(Long userId, String username, String module, String action, String target, String detail, String result) {
        db.update("INSERT INTO sys_audit_log(user_id,username,module,action,target,detail,ip,result,created_at) VALUES(?,?,?,?,?,?,?,?,?)",
                userId, username, module, action, cut(target, 200), cut(detail, 1000), "", result, LocalDateTime.now());
    }

    private String cut(String s, int len) {
        if (s == null) return "";
        return s.length() > len ? s.substring(0, len) : s;
    }
}
