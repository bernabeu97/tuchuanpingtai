package com.videoiot.security;

public class AuthContext {
    private static final ThreadLocal<TokenStore.Session> HOLDER = new ThreadLocal<>();
    public static void set(TokenStore.Session s) { HOLDER.set(s); }
    public static TokenStore.Session get() { return HOLDER.get(); }
    public static void clear() { HOLDER.remove(); }
    public static String username() {
        TokenStore.Session s = HOLDER.get();
        return s == null ? "system" : s.username;
    }
}
