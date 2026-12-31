package com.videoiot.security;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class TokenStore {

    public static class Session {
        public long userId;
        public String username;
        public String nickname;
        public long roleId;
        public String roleCode;
        public long orgId;
        public long expireAt;
    }

    private final Map<String, Session> tokens = new ConcurrentHashMap<>();

    public String create(long userId, String username, String nickname, long roleId, String roleCode, long orgId, int timeoutMinutes) {
        String token = UUID.randomUUID().toString().replace("-", "");
        Session s = new Session();
        s.userId = userId;
        s.username = username;
        s.nickname = nickname;
        s.roleId = roleId;
        s.roleCode = roleCode;
        s.orgId = orgId;
        s.expireAt = System.currentTimeMillis() + timeoutMinutes * 60_000L;
        tokens.put(token, s);
        return token;
    }

    public Session get(String token) {
        if (token == null) return null;
        Session s = tokens.get(token);
        if (s == null) return null;
        if (s.expireAt < System.currentTimeMillis()) {
            tokens.remove(token);
            return null;
        }
        return s;
    }

    public void remove(String token) {
        if (token != null) tokens.remove(token);
    }

    public void removeByUser(long userId) {
        tokens.entrySet().removeIf(e -> e.getValue().userId == userId);
    }

    public void touch(String token, int timeoutMinutes) {
        Session s = tokens.get(token);
        if (s != null) s.expireAt = System.currentTimeMillis() + timeoutMinutes * 60_000L;
    }

    public int size() {
        return tokens.size();
    }
}
