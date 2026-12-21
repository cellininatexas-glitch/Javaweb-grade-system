package com.gradesystem.grade.api;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("认证、权限与个人中心接口集成测试")
class AuthApiIntegrationTest extends ApiIntegrationTestBase {

    @Test
    @DisplayName("IT-AUTH-01 管理员账号可登录并取得 JWT")
    void adminLoginReturnsToken() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", ADMIN, "password", ADMIN_PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.user.username").value(ADMIN))
                .andExpect(jsonPath("$.data.user.userType").value("ADMIN"))
                .andReturn();
        assertFalse(node(result).path("data").path("token").asText().isBlank());
    }

    @Test
    @DisplayName("IT-AUTH-02 错误密码登录返回 401 且不泄露账号是否存在")
    void wrongPasswordReturnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "teacher1", "password", "Wrong@123"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40100))
                .andExpect(jsonPath("$.message").value("账号或密码错误"));
    }

    @Test
    @DisplayName("IT-AUTH-03 未携带令牌访问受保护接口返回 401")
    void missingTokenReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40100));
    }

    @Test
    @DisplayName("IT-AUTH-04 伪造令牌访问受保护接口返回 401")
    void forgedTokenReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer("eyJhbGciOiJIUzI1NiJ9.invalid.signature")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40100));
    }

    @Test
    @DisplayName("IT-AUTH-05 三种角色读取当前用户时返回各自数据范围与权限")
    void rolesReturnScopedMe() throws Exception {
        JsonNode admin = node(mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(adminToken())))
                .andExpect(status().isOk()).andReturn());
        assertEquals("ADMIN", admin.path("data").path("userType").asText());
        assertEquals(37, admin.path("data").path("permissions").size());

        JsonNode teacher = node(mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isOk()).andReturn());
        assertEquals("TEACHER", teacher.path("data").path("userType").asText());
        assertEquals(1, teacher.path("data").path("teacher").path("id").asLong());
        assertEquals(12, teacher.path("data").path("permissions").size());

        JsonNode student = node(mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(student1Token())))
                .andExpect(status().isOk()).andReturn());
        assertEquals("STUDENT", student.path("data").path("userType").asText());
        assertEquals(1, student.path("data").path("student").path("id").asLong());
        assertEquals(6, student.path("data").path("permissions").size());
    }

    @Test
    @DisplayName("IT-AUTH-06 禁用账号无法登录，且已有令牌立即失效")
    void disabledAccountIsRejectedImmediately() throws Exception {
        String admin = adminToken();
        String oldTeacherToken = teacher1Token();
        mockMvc.perform(put("/api/v1/system/users/2/status")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", 0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", TEACHER1, "password", TEACHER_PASSWORD))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("账号已被禁用，请联系管理员"));

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(oldTeacherToken)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("IT-AUTH-07 学生与教师不能访问系统管理接口")
    void nonAdminCannotAccessSystemManagement() throws Exception {
        mockMvc.perform(get("/api/v1/system/users").header("Authorization", bearer(student1Token())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/system/roles").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("IT-AUTH-08 教师不能读取其他教师教学班，学生不能访问教学班")
    void teachingClassScopeIsEnforced() throws Exception {
        mockMvc.perform(get("/api/v1/teaching-classes/31").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/teaching-classes").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(4));
        mockMvc.perform(get("/api/v1/teaching-classes").header("Authorization", bearer(student1Token())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("IT-AUTH-09 个人资料更新成功并同步当前用户信息")
    void profileUpdateWorks() throws Exception {
        String token = student1Token();
        mockMvc.perform(put("/api/v1/auth/profile")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("realName", "测试学生甲", "phone", "13800001234", "email", "student.test@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.realName").value("测试学生甲"))
                .andExpect(jsonPath("$.data.email").value("student.test@example.com"))
                .andExpect(jsonPath("$.data.student.name").value("测试学生甲"));
    }

    @Test
    @DisplayName("IT-AUTH-10 修改密码时原密码错误返回业务码 40010")
    void wrongOldPasswordReturnsBusinessCode() throws Exception {
        mockMvc.perform(put("/api/v1/auth/password")
                        .header("Authorization", bearer(student1Token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("oldPassword", "Wrong123", "newPassword", "NewPass123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40010))
                .andExpect(jsonPath("$.message").value("原密码不正确"));
    }

    @Test
    @DisplayName("IT-AUTH-11 新密码格式不合法时由校验层拒绝")
    void weakNewPasswordIsRejected() throws Exception {
        mockMvc.perform(put("/api/v1/auth/password")
                        .header("Authorization", bearer(student1Token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("oldPassword", STUDENT_PASSWORD, "newPassword", "12345678"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
    }

    @Test
    @DisplayName("IT-AUTH-12 修改密码成功后可使用新密码登录")
    void passwordChangePersistsForLogin() throws Exception {
        String token = student1Token();
        mockMvc.perform(put("/api/v1/auth/password")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("oldPassword", STUDENT_PASSWORD, "newPassword", "NewPass123"))))
                .andExpect(status().isOk());
        assertFalse(token(STUDENT1, "NewPass123").isBlank());
    }

    @Test
    @DisplayName("IT-AUTH-13 退出接口记录操作日志，JWT 过期前仍为无状态可用")
    void logoutIsLoggedButTokenRemainsStateless() throws Exception {
        String admin = adminToken();
        String student = student1Token();
        mockMvc.perform(post("/api/v1/auth/logout").header("Authorization", bearer(student)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(student)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/logs/operation")
                        .param("keyword", "student1")
                        .param("size", "50")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.records[0].action").value("退出登录"));
    }

    @Test
    @DisplayName("IT-AUTH-14 操作日志不包含密码或令牌")
    void logoutLogDoesNotExposeTokenOrPassword() throws Exception {
        String student = student1Token();
        mockMvc.perform(post("/api/v1/auth/logout").header("Authorization", bearer(student)))
                .andExpect(status().isOk());
        MvcResult logs = mockMvc.perform(get("/api/v1/logs/operation")
                        .param("keyword", "student1").param("size", "100")
                        .header("Authorization", bearer(adminToken())))
                .andExpect(status().isOk()).andReturn();
        JsonNode record = node(logs).path("data").path("records").get(0);
        assertEquals("退出登录", record.path("action").asText());
        assertFalse(record.path("detail").asText().contains(STUDENT_PASSWORD));
        assertFalse(record.path("detail").asText().contains(student));
    }

    @Test
    @DisplayName("IT-AUTH-15 管理员可读取角色列表与权限树")
    void adminCanReadPermissionTreeAndRoles() throws Exception {
        String admin = adminToken();
        mockMvc.perform(get("/api/v1/system/roles").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].permissionCount").value(37));
        mockMvc.perform(get("/api/v1/system/permissions/tree").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(19))
                .andExpect(jsonPath("$.data[0].children").isArray());
    }
}