package com.hsr.ticket.common;

import com.hsr.ticket.util.JwtUtil;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录鉴权拦截器。
 *
 * <p>从 Authorization: Bearer xxx 解析 JWT，写入 {@link AuthContext}；
 * <p>对 /api/admin/** 额外要求 ADMIN 角色。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;

    public AuthInterceptor(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 预检请求直接放行
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new BizException(401, "未登录或登录已过期");
        }

        Claims claims = jwtUtil.parse(header.substring(7));
        if (claims == null) {
            throw new BizException(401, "登录已过期，请重新登录");
        }

        AuthContext.CurrentUser user = new AuthContext.CurrentUser(
                Long.parseLong(claims.getSubject()),
                String.valueOf(claims.get("username")),
                String.valueOf(claims.get("role")));
        AuthContext.set(user);

        String uri = request.getRequestURI();
        if (uri.startsWith("/api/admin") && !user.isAdmin()) {
            throw new BizException(403, "需要管理员权限");
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        AuthContext.clear();
    }
}