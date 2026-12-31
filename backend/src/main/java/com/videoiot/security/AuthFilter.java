package com.videoiot.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.videoiot.common.ApiResponse;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Set;

@Component
public class AuthFilter implements Filter {

    private final TokenStore tokenStore;
    private final ObjectMapper mapper = new ObjectMapper();

    private static final Set<String> WHITE_LIST = Set.of(
            "/api/auth/login", "/api/auth/captcha", "/api/health",
            "/api/open/stream", "/api/open/alerts", "/api/open/devices", "/api/open/users",
            "/api/screen/"
    );

    public AuthFilter(TokenStore tokenStore) {
        this.tokenStore = tokenStore;
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;
        String uri = request.getRequestURI();
        if (!uri.startsWith("/api/")) {
            chain.doFilter(req, res);
            return;
        }
        for (String w : WHITE_LIST) {
            if (uri.equals(w) || uri.startsWith(w)) {
                chain.doFilter(req, res);
                return;
            }
        }
        String token = request.getHeader("Authorization");
        if (token != null && token.startsWith("Bearer ")) token = token.substring(7);
        TokenStore.Session s = tokenStore.get(token);
        if (s == null) {
            response.setStatus(401);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write(mapper.writeValueAsString(ApiResponse.fail(401, "未登录或登录已过期")));
            return;
        }
        AuthContext.set(s);
        try {
            chain.doFilter(req, res);
        } finally {
            AuthContext.clear();
        }
    }
}
