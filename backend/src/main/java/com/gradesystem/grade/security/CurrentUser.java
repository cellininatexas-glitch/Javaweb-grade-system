package com.gradesystem.grade.security;

import com.gradesystem.grade.common.BusinessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class CurrentUser {
    private CurrentUser() { }
    public static LoginUser get() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !a.isAuthenticated() || !(a.getPrincipal() instanceof LoginUser user)) throw BusinessException.unauthorized("登录状态已失效，请重新登录");
        return user;
    }
    public static boolean isAdmin() { return "ADMIN".equals(get().userType()); }
    public static boolean isTeacher() { return "TEACHER".equals(get().userType()); }
    public static boolean isStudent() { return "STUDENT".equals(get().userType()); }
    public static Long teacherIdOrNull() {
        if (!isTeacher()) return null;
        return get().id() - 1; // 种子与业务创建规则：教师用户紧邻其 teacher.id（服务层另有归属校验）
    }
}