package com.minimall.common;

/**
 * 当前登录用户（由 AuthInterceptor 解析 JWT 后放入请求）。
 */
public record LoginUser(long id, String role) {

    public boolean isAdmin() {
        return Roles.ADMIN.equals(role);
    }
}
