package com.minimall.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 解析 Authorization: Bearer <token>，并按 @RequireLogin / @RequireAdmin 做鉴权。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String LOGIN_USER_ATTR = "miniMall.loginUser";

    private final JwtService jwtService;

    public AuthInterceptor(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }
        RequireAdmin requireAdmin = findAnnotation(handlerMethod, RequireAdmin.class);
        RequireLogin requireLogin = findAnnotation(handlerMethod, RequireLogin.class);
        if (requireAdmin == null && requireLogin == null) {
            return true;
        }
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        JwtService.JwtClaims claims = jwtService.parse(header.substring("Bearer ".length()).trim());
        if (claims == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (requireAdmin != null && !Roles.ADMIN.equals(claims.role())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        request.setAttribute(LOGIN_USER_ATTR, new LoginUser(claims.userId(), claims.role()));
        return true;
    }

    private <A extends java.lang.annotation.Annotation> A findAnnotation(HandlerMethod handlerMethod, Class<A> type) {
        A annotation = handlerMethod.getMethodAnnotation(type);
        if (annotation != null) {
            return annotation;
        }
        return handlerMethod.getBeanType().getAnnotation(type);
    }
}
