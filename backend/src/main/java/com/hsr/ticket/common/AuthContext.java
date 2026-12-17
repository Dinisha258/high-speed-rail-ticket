package com.hsr.ticket.common;

/**
 * 当前登录用户上下文（ThreadLocal）。
 */
public final class AuthContext {

    public record CurrentUser(Long userId, String username, String role) {
        public boolean isAdmin() {
            return "ADMIN".equals(role);
        }
    }

    private static final ThreadLocal<CurrentUser> HOLDER = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void set(CurrentUser user) {
        HOLDER.set(user);
    }

    public static CurrentUser get() {
        return HOLDER.get();
    }

    public static Long userId() {
        CurrentUser u = HOLDER.get();
        return u == null ? null : u.userId();
    }

    public static String username() {
        CurrentUser u = HOLDER.get();
        return u == null ? null : u.username();
    }

    public static boolean isAdmin() {
        CurrentUser u = HOLDER.get();
        return u != null && u.isAdmin();
    }

    /** 取当前用户，未登录直接抛 401。 */
    public static CurrentUser require() {
        CurrentUser u = HOLDER.get();
        if (u == null) {
            throw new BizException(401, "请先登录");
        }
        return u;
    }

    public static Long requireUserId() {
        return require().userId();
    }

    public static void clear() {
        HOLDER.remove();
    }
}