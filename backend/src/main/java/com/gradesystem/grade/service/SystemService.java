package com.gradesystem.grade.service;

import com.gradesystem.grade.common.BusinessException;
import com.gradesystem.grade.common.PageResult;
import com.gradesystem.grade.dto.SystemDtos.*;
import com.gradesystem.grade.mapper.CustomSqlMapper;
import com.gradesystem.grade.mapper.DynamicSqlMapper;
import com.gradesystem.grade.mapper.QuerySpec;
import com.gradesystem.grade.security.LoginUser;
import com.gradesystem.grade.security.OperationLogInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class SystemService {
    private final DynamicSqlMapper mapper;
    private final CustomSqlMapper customMapper;
    private final PasswordEncoder encoder;
    private static final String DEFAULT_PASSWORD = "Grade@123";

    public static void require(LoginUser user, String perm) {
        if (!user.has(perm)) throw BusinessException.forbidden("无权执行该操作");
    }

    public PageResult<Map<String, Object>> users(int page, int size, String keyword, String userType, Integer status) {
        QuerySpec q = QuerySpec.of("u.id,u.username,u.real_name AS realName,u.user_type AS userType,u.phone,u.email,u.status,u.last_login_at AS lastLoginAt,u.created_at AS createdAt,r.code AS roleCode,r.name AS roleName",
                "sys_user u JOIN sys_user_role ur ON ur.user_id=u.id JOIN sys_role r ON r.id=ur.role_id")
                .order("u.id ASC").page(page, size);
        if (keyword != null && !keyword.isBlank()) q.and("(u.username LIKE CONCAT('%',?,'%') OR u.real_name LIKE CONCAT('%',?,'%') OR u.phone LIKE CONCAT('%',?,'%'))", keyword.trim(), keyword.trim(), keyword.trim());
        if (userType != null && !userType.isBlank()) q.and("u.user_type = ?", userType);
        if (status != null) q.and("u.status = ?", status);
        return PageResult.of(mapper.selectList(q), mapper.count(q), q.page, q.size);
    }

    @Transactional
    public Map<String, Object> createUser(UserRequest req) {
        if (mapper.count(QuerySpec.of("*", "sys_user").and("username = ?", req.username().trim())) > 0) throw BusinessException.conflict("账号已存在");
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("username", req.username().trim());
        v.put("password", encoder.encode(DEFAULT_PASSWORD));
        v.put("real_name", req.realName().trim());
        v.put("user_type", req.userType());
        v.put("phone", blank(req.phone()));
        v.put("email", blank(req.email()));
        v.put("status", req.status() == null ? 1 : req.status());
        mapper.insert("sys_user", v);
        long id = mapper.lastInsertId();
        List<Map<String, Object>> roleRows = mapper.selectList(QuerySpec.of("id", "sys_role").and("code = ?", req.userType()).unpaged(1));
        long roleId = roleRows.isEmpty() ? 1L : ((Number) roleRows.get(0).get("id")).longValue();
        mapper.insert("sys_user_role", Map.of("user_id", id, "role_id", roleId));
        OperationLogInterceptor.mark("新增用户", "新增账号[" + req.username().trim() + "]，角色[" + req.userType() + "]，初始状态" + statusText(v.get("status")));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", id);
        out.put("initialPassword", DEFAULT_PASSWORD);
        return out;
    }

    @Transactional
    public void updateUser(LoginUser op, long id, UserRequest req) {
        Map<String, Object> old = mapper.findById("sys_user", id);
        if (old == null) throw BusinessException.notFound("用户不存在");
        QuerySpec dup = QuerySpec.of("id", "sys_user").and("username = ?", req.username().trim()).and("id <> ?", id);
        if (mapper.count(dup) > 0) throw BusinessException.conflict("账号已存在");
        int oldStatus = ((Number) old.get("status")).intValue();
        int newStatus = req.status() == null ? oldStatus : req.status();
        if (id == 1 && (!"admin".equals(req.username().trim()) || newStatus == 0)) throw new BusinessException("内置管理员账号不可改名或禁用");
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("username", req.username().trim());
        v.put("real_name", req.realName().trim());
        v.put("phone", blank(req.phone()));
        v.put("email", blank(req.email()));
        v.put("status", newStatus);
        mapper.updateById("sys_user", id, v);
        String type = String.valueOf(old.get("user_type"));
        syncProfile(id, type, req.realName().trim(), blank(req.phone()), blank(req.email()), newStatus);
        OperationLogInterceptor.mark("修改用户", "修改账号[" + old.get("username") + "]资料，状态由" + statusText(oldStatus) + "变为" + statusText(newStatus) + "，账号类型保持不变");
    }

    @Transactional
    public void setStatus(LoginUser op, long id, int status) {
        if (status != 0 && status != 1) throw new BusinessException("账号状态不合法");
        if (id == op.id() && status == 0) throw new BusinessException("不能禁用当前登录账号");
        Map<String, Object> old = mapper.findById("sys_user", id);
        if (old == null) throw BusinessException.notFound("用户不存在");
        if (id == 1 && status == 0) throw new BusinessException("内置管理员不可禁用");
        int oldStatus = ((Number) old.get("status")).intValue();
        mapper.updateById("sys_user", id, Map.of("status", status));
        syncStatus(id, String.valueOf(old.get("user_type")), status);
        OperationLogInterceptor.mark(status == 1 ? "启用用户" : "禁用用户", "账号[" + old.get("username") + "]状态由" + statusText(oldStatus) + "变为" + statusText(status));
    }

    @Transactional
    public Map<String, Object> resetPassword(LoginUser op, long id) {
        if (id == op.id()) throw new BusinessException("请在个人中心修改自己的密码");
        Map<String, Object> old = mapper.findById("sys_user", id);
        if (old == null) throw BusinessException.notFound("用户不存在");
        mapper.updateById("sys_user", id, Map.of("password", encoder.encode(DEFAULT_PASSWORD)));
        OperationLogInterceptor.mark("重置用户密码", "将账号[" + old.get("username") + "]密码重置为系统初始密码（不记录密码明文）");
        return Map.of("initialPassword", DEFAULT_PASSWORD);
    }

    public List<Map<String, Object>> roles() {
        return mapper.selectList(QuerySpec.of("r.id,r.code,r.name,r.description,(SELECT COUNT(*) FROM sys_user_role ur WHERE ur.role_id=r.id) AS userCount,(SELECT COUNT(*) FROM sys_role_permission rp WHERE rp.role_id=r.id) AS permissionCount", "sys_role r").order("r.id").unpaged(500));
    }

    public List<Long> rolePermissions(long roleId) {
        if (mapper.findById("sys_role", roleId) == null) throw BusinessException.notFound("角色不存在");
        return mapper.selectList(QuerySpec.of("permission_id AS permissionId", "sys_role_permission").and("role_id = ?", roleId).order("permission_id").unpaged(500)).stream().map(m -> ((Number) m.get("permissionId")).longValue()).toList();
    }

    @Transactional
    public void updateRolePermissions(LoginUser op, long roleId, List<Long> ids) {
        if (roleId == 1) throw new BusinessException("系统管理员角色默认拥有全部权限，不允许收窄");
        Map<String, Object> role = mapper.findById("sys_role", roleId);
        if (role == null) throw BusinessException.notFound("角色不存在");
        if (ids == null) throw new BusinessException("权限列表不能为空");
        LinkedHashSet<Long> unique = new LinkedHashSet<>();
        for (Long pid : ids) {
            if (pid == null) throw new BusinessException("权限ID不能为空");
            if (mapper.findById("sys_permission", pid) == null) throw new BusinessException("权限不存在: " + pid);
            unique.add(pid);
        }
        int beforeCount = (int) mapper.count(QuerySpec.of("*", "sys_role_permission").and("role_id = ?", roleId));
        customMapper.deleteRolePermissions(roleId);
        for (Long pid : unique) mapper.insert("sys_role_permission", Map.of("role_id", roleId, "permission_id", pid));
        OperationLogInterceptor.mark("角色权限授权", "角色[" + role.get("code") + "]权限数量由 " + beforeCount + " 项调整为 " + unique.size() + " 项");
    }

    public List<Map<String, Object>> permissionTree() {
        List<Map<String, Object>> all = mapper.selectList(QuerySpec.of("id,code,name,type,parent_id AS parentId,path,icon,sort_no AS sortNo", "sys_permission").order("sort_no,id").unpaged(500));
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> p : all) {
            if (p.get("parentId") == null) { p.put("children", new ArrayList<Map<String, Object>>()); roots.add(p); }
        }
        for (Map<String, Object> p : all) {
            if (p.get("parentId") != null) {
                long parent = ((Number) p.get("parentId")).longValue();
                roots.stream().filter(r -> ((Number) r.get("id")).longValue() == parent).findFirst().ifPresent(r -> {
                    @SuppressWarnings("unchecked") List<Map<String, Object>> ch = (List<Map<String, Object>>) r.get("children");
                    ch.add(p);
                });
            }
        }
        return roots;
    }

    private void syncProfile(long userId, String type, String name, String phone, String email, int status) {
        String table = switch (type) { case "STUDENT" -> "student"; case "TEACHER" -> "teacher"; default -> null; };
        if (table == null) return;
        Map<String, Object> profile = mapper.selectList(QuerySpec.of("id", table).and("user_id = ?", userId).unpaged(1)).stream().findFirst().orElse(null);
        if (profile == null) return;
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("name", name); v.put("phone", phone); v.put("email", email); v.put("status", status);
        mapper.updateById(table, ((Number) profile.get("id")).longValue(), v);
    }

    private void syncStatus(long userId, String type, int status) {
        String table = switch (type) { case "STUDENT" -> "student"; case "TEACHER" -> "teacher"; default -> null; };
        if (table == null) return;
        Map<String, Object> profile = mapper.selectList(QuerySpec.of("id", table).and("user_id = ?", userId).unpaged(1)).stream().findFirst().orElse(null);
        if (profile != null) mapper.updateById(table, ((Number) profile.get("id")).longValue(), Map.of("status", status));
    }

    private String statusText(Object status) {
        return status instanceof Number n && n.intValue() == 1 ? "启用" : "禁用";
    }

    private String blank(String s) { return s == null ? "" : s.trim(); }
}
