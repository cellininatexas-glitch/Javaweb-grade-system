package com.gradesystem.grade.service;

import com.gradesystem.grade.common.BusinessException;
import com.gradesystem.grade.dto.AuthDtos.*;
import com.gradesystem.grade.mapper.CustomSqlMapper;
import com.gradesystem.grade.mapper.DynamicSqlMapper;
import com.gradesystem.grade.security.JwtService;
import com.gradesystem.grade.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final CustomSqlMapper custom; private final DynamicSqlMapper mapper; private final PasswordEncoder encoder; private final JwtService jwt;
    @Transactional
    public Map<String, Object> login(LoginRequest req) {
        Map<String, Object> user = custom.findLoginUser(req.username().trim());
        if (user == null || !encoder.matches(req.password(), String.valueOf(user.get("password")))) {
            log(req.username(), "认证", "登录", "FAIL", "账号或密码错误");
            throw BusinessException.unauthorized("账号或密码错误");
        }
        if (((Number) user.get("status")).intValue() != 1) { log(req.username(), "认证", "登录", "FAIL", "账号已禁用"); throw BusinessException.forbidden("账号已被禁用，请联系管理员"); }
        long id = ((Number) user.get("id")).longValue();
        mapper.updateById("sys_user", id, Map.of("last_login_at", new java.sql.Timestamp(System.currentTimeMillis())));
        log(String.valueOf(user.get("username")), "认证", "登录", "SUCCESS", "登录成功");
        Map<String, Object> data = new LinkedHashMap<>(); data.put("token", jwt.create(id, req.username(), String.valueOf(user.get("userType")))); data.put("user", me(id)); return data;
    }
    public Map<String, Object> me(long userId) {
        Map<String, Object> user = mapper.findById("sys_user", userId);
        if (user == null) throw BusinessException.notFound("用户不存在");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", user.get("id")); out.put("username", user.get("username")); out.put("realName", user.get("real_name")); out.put("userType", user.get("user_type"));
        out.put("phone", user.get("phone")); out.put("email", user.get("email")); out.put("lastLoginAt", user.get("last_login_at"));
        List<String> perms = custom.findPermissions(userId); out.put("permissions", perms); out.put("menus", custom.findMenus(userId));
        String type = String.valueOf(user.get("user_type"));
        if ("STUDENT".equals(type)) out.put("student", custom.findStudentByUser(userId));
        if ("TEACHER".equals(type)) out.put("teacher", custom.findTeacherByUser(userId));
        return out;
    }
    @Transactional
    public Map<String, Object> updateProfile(LoginUser user, ProfileRequest req) {
        mapper.updateById("sys_user", user.id(), Map.of("real_name", req.realName().trim(), "phone", req.phone() == null ? "" : req.phone().trim(), "email", req.email() == null ? "" : req.email().trim()));
        if ("STUDENT".equals(user.userType())) { Map<String,Object> s = custom.findStudentByUser(user.id()); if (s != null) mapper.updateById("student", ((Number)s.get("id")).longValue(), Map.of("name",req.realName().trim(),"phone",req.phone()==null?"":req.phone().trim(),"email",req.email()==null?"":req.email().trim())); }
        if ("TEACHER".equals(user.userType())) { Map<String,Object> t = custom.findTeacherByUser(user.id()); if (t != null) mapper.updateById("teacher", ((Number)t.get("id")).longValue(), Map.of("name",req.realName().trim(),"phone",req.phone()==null?"":req.phone().trim(),"email",req.email()==null?"":req.email().trim())); }
        return me(user.id());
    }
    @Transactional
    public void changePassword(LoginUser user, PasswordRequest req) {
        Map<String, Object> db = mapper.findById("sys_user", user.id());
        if (!encoder.matches(req.oldPassword(), String.valueOf(db.get("password")))) throw new BusinessException(40010, "原密码不正确");
        if (encoder.matches(req.newPassword(), String.valueOf(db.get("password")))) throw new BusinessException("新密码不能与原密码相同");
        mapper.updateById("sys_user", user.id(), Map.of("password", encoder.encode(req.newPassword())));
    }
    /** JWT 无状态退出仅由操作日志拦截器记录，不伪造服务端会话销毁。 */
    public void logout(LoginUser user) { /* no-op */ }
    public void log(String username, String module, String action, String result, String detail) {
        try { Map<String,Object> v=new LinkedHashMap<>(); v.put("username",username); v.put("module",module); v.put("action",action); v.put("method","POST"); v.put("path","/api/v1/auth/login"); v.put("result",result); v.put("detail",detail); v.put("ip","127.0.0.1"); mapper.insert("sys_operation_log",v); } catch(Exception ignored) { }
    }
}