package com.gradesystem.grade.security;

import java.util.List;

/** 已认证用户快照。每次请求由 JWT 中 userId 回查数据库，确保禁用立即生效。 */
public record LoginUser(Long id, String username, String realName, String userType, String roleName, List<String> permissions) {
    public boolean has(String permission) { return permissions != null && permissions.contains(permission); }
}