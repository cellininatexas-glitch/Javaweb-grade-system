package com.gradesystem.grade.api;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("系统管理、基础数据与教学班接口集成测试")
class AdminAndTeachingApiIntegrationTest extends ApiIntegrationTestBase {

    private static Map<String, Object> body(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }

    private Map<String, Object> teachingClassBody(String code, int capacity, String usual, String midterm, String fin, List<Long> classIds) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", code);
        m.put("courseId", 1);
        m.put("teacherId", 1);
        m.put("semesterId", 3);
        m.put("capacity", capacity);
        m.put("usualRatio", new BigDecimal(usual));
        m.put("midtermRatio", new BigDecimal(midterm));
        m.put("finalRatio", new BigDecimal(fin));
        m.put("classIds", classIds);
        return m;
    }

    private Map<String, Object> semesterBody(String academicYear, int term, String name, String startDate, String endDate) {
        return body("academicYear", academicYear, "term", term, "name", name,
                "startDate", startDate, "endDate", endDate,
                "selectStart", "2027-08-20 08:00:00", "selectEnd", "2027-09-05 23:59:00",
                "entryStart", "2027-12-15 08:00:00", "entryEnd", "2027-12-31 23:59:00", "isCurrent", 0);
    }

    private long createTeachingClass(String token, Map<String, Object> payload) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/teaching-classes")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        long id = node(result).path("data").path("id").asLong();
        assertTrue(id > 0);
        return id;
    }

    @Test
    @DisplayName("IT-ADMIN-01 管理员用户列表分页筛选：总数 259，学生 240，教师 18，启用 259")
    void userListSupportsFilters() throws Exception {
        String token = adminToken();
        mockMvc.perform(get("/api/v1/system/users").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(259))
                .andExpect(jsonPath("$.data.records.length()").value(10));
        mockMvc.perform(get("/api/v1/system/users").param("userType", "STUDENT").param("size", "1").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(240))
                .andExpect(jsonPath("$.data.records.length()").value(1));
        mockMvc.perform(get("/api/v1/system/users").param("userType", "TEACHER").param("size", "1").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(18));
        mockMvc.perform(get("/api/v1/system/users").param("status", "1").param("size", "1").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(259));
        mockMvc.perform(get("/api/v1/system/users").param("keyword", "admin").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].username").value("admin"))
                .andExpect(jsonPath("$.data.records[0].roleCode").value("ADMIN"));
    }

    @Test
    @DisplayName("IT-ADMIN-02 新增用户返回系统初始密码 Grade@123 并可登录，重复账号 409，非法账号 400")
    void createUserReturnsInitialPasswordAndRejectsDuplicates() throws Exception {
        String token = adminToken();
        Map<String, Object> req = body("username", "it_teacher_01", "realName", "集成测试教师", "userType", "TEACHER",
                "phone", "13800000000", "email", "it_teacher_01@grade.example");
        mockMvc.perform(post("/api/v1/system/users").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.initialPassword").value("Grade@123"));
        mockMvc.perform(post("/api/v1/system/users").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40900))
                .andExpect(jsonPath("$.message").value("账号已存在"));
        mockMvc.perform(post("/api/v1/system/users").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("username", "ab", "realName", "非法账号", "userType", "TEACHER"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000))
                .andExpect(jsonPath("$.message").value("账号须为 3-30 位字母、数字或下划线"));
        String newToken = token("it_teacher_01", "Grade@123");
        assertFalse(newToken.isBlank());
        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(newToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("it_teacher_01"))
                .andExpect(jsonPath("$.data.userType").value("TEACHER"));
    }

    @Test
    @DisplayName("IT-ADMIN-03 内置管理员不可改名或禁用，当前账号不可禁用，其他管理员也不能禁用内置管理员")
    void builtinAdminIsProtected() throws Exception {
        String token = adminToken();
        mockMvc.perform(put("/api/v1/system/users/1").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("username", "admin_renamed", "realName", "系统管理员", "userType", "ADMIN", "status", 1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.message").value("内置管理员账号不可改名或禁用"));
        mockMvc.perform(put("/api/v1/system/users/1/status").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body("status", 0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("不能禁用当前登录账号"));

        mockMvc.perform(post("/api/v1/system/users").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("username", "it_admin_02", "realName", "第二管理员", "userType", "ADMIN"))))
                .andExpect(status().isOk());
        String secondAdmin = token("it_admin_02", "Grade@123");
        mockMvc.perform(put("/api/v1/system/users/1/status").header("Authorization", bearer(secondAdmin))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body("status", 0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("内置管理员不可禁用"));

        mockMvc.perform(put("/api/v1/system/users/2/status").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body("status", 0))))
                .andExpect(status().isOk());
        MvcResult listed = mockMvc.perform(get("/api/v1/system/users").param("keyword", "teacher1").param("size", "50")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn();
        JsonNode records = node(listed).path("data").path("records");
        boolean found = false;
        for (JsonNode r : records) {
            if ("teacher1".equals(r.path("username").asText())) {
                found = true;
                assertEquals(0, r.path("status").asInt());
            }
        }
        assertTrue(found, "禁用后应能查询到 teacher1 且状态为 0");
    }

    @Test
    @DisplayName("IT-ADMIN-04 不能重置自己的密码，重置他人返回初始密码并可立即登录，未知用户 404")
    void resetPasswordFlow() throws Exception {
        String token = adminToken();
        mockMvc.perform(put("/api/v1/system/users/1/reset-password").header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("请在个人中心修改自己的密码"));
        mockMvc.perform(put("/api/v1/system/users/80/reset-password").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.initialPassword").value("Grade@123"));
        assertFalse(token("student61", "Grade@123").isBlank());
        mockMvc.perform(put("/api/v1/system/users/99999/reset-password").header("Authorization", bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400))
                .andExpect(jsonPath("$.message").value("用户不存在"));
    }

    @Test
    @DisplayName("IT-ADMIN-05 角色列表与权限树可读，系统管理员角色权限不可收窄，未知角色 404")
    void rolesAndPermissionTree() throws Exception {
        String token = adminToken();
        MvcResult roles = mockMvc.perform(get("/api/v1/system/roles").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].code").value("ADMIN"))
                .andExpect(jsonPath("$.data[0].permissionCount").value(37))
                .andExpect(jsonPath("$.data[1].code").value("TEACHER"))
                .andExpect(jsonPath("$.data[1].permissionCount").value(12))
                .andExpect(jsonPath("$.data[1].userCount").value(18))
                .andExpect(jsonPath("$.data[2].code").value("STUDENT"))
                .andExpect(jsonPath("$.data[2].permissionCount").value(6))
                .andExpect(jsonPath("$.data[2].userCount").value(240))
                .andReturn();
        assertTrue(node(roles).path("data").get(0).path("description").isTextual() || node(roles).path("data").get(0).path("description").isNull());

        mockMvc.perform(put("/api/v1/system/roles/1/permissions").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body("permissionIds", List.of(1, 11)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("系统管理员角色默认拥有全部权限，不允许收窄"));
        mockMvc.perform(put("/api/v1/system/roles/999/permissions").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body("permissionIds", List.of(1)))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("角色不存在"));
        MvcResult tree = mockMvc.perform(get("/api/v1/system/permissions/tree").header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn();
        JsonNode roots = node(tree).path("data");
        assertTrue(roots.size() > 0, "权限树不应为空");
        assertTrue(roots.get(0).path("children").isArray());
    }

    @Test
    @DisplayName("IT-ADMIN-06 教师角色权限可调整并恢复原状，未知权限 ID 被拒绝")
    void teacherRolePermissionsCanBeUpdatedAndRestored() throws Exception {
        String token = adminToken();
        List<Long> original = new ArrayList<>();
        for (JsonNode n : node(mockMvc.perform(get("/api/v1/system/roles/2/permissions").header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn()).path("data")) original.add(n.asLong());
        assertEquals(12, original.size());
        assertEquals(List.of(1L, 11L, 12L, 14L, 15L, 16L, 19L, 122L, 123L, 125L, 127L, 129L), original);

        List<Long> reduced = original.subList(0, 11);
        mockMvc.perform(put("/api/v1/system/roles/2/permissions").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body("permissionIds", reduced))))
                .andExpect(status().isOk());
        MvcResult afterReduce = mockMvc.perform(get("/api/v1/system/roles/2/permissions").header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(11)).andReturn();
        for (JsonNode n : node(afterReduce).path("data")) assertNotEquals(129L, n.asLong());

        mockMvc.perform(put("/api/v1/system/roles/2/permissions").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body("permissionIds", List.of(1, 99999)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("权限不存在: 99999"));

        mockMvc.perform(put("/api/v1/system/roles/2/permissions").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body("permissionIds", original))))
                .andExpect(status().isOk());
        MvcResult restored = mockMvc.perform(get("/api/v1/system/roles/2/permissions").header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(12)).andReturn();
        List<Long> now = new ArrayList<>();
        for (JsonNode n : node(restored).path("data")) now.add(n.asLong());
        assertEquals(original, now);
    }

    @Test
    @DisplayName("IT-ADMIN-07 基础数据下拉选项对任意登录用户开放，学生无权维护基础数据")
    void optionsAreAvailableToAllLoggedInUsers() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/base/options").header("Authorization", bearer(student1Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.colleges.length()").value(3))
                .andExpect(jsonPath("$.data.majors.length()").value(6))
                .andExpect(jsonPath("$.data.classes.length()").value(8))
                .andExpect(jsonPath("$.data.teachers.length()").value(18))
                .andExpect(jsonPath("$.data.courses.length()").value(20))
                .andExpect(jsonPath("$.data.semesters.length()").value(3))
                .andExpect(jsonPath("$.data.students.length()").value(240))
                .andReturn();
        JsonNode data = node(result).path("data");
        for (String key : List.of("colleges", "majors", "classes", "teachers", "courses", "semesters", "students")) {
            assertTrue(data.path(key).isArray(), key + " 应为数组");
        }
        mockMvc.perform(post("/api/v1/base/colleges").header("Authorization", bearer(student1Token()))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body("code", "X", "name", "越权学院", "description", "x"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300))
                .andExpect(jsonPath("$.message").value("无权执行该操作"));
    }

    @Test
    @DisplayName("IT-ADMIN-08 新增学院可查询可删除，重复代码 409，被专业/教师/课程引用的学院不可删除")
    void collegeCrudAndReferenceProtection() throws Exception {
        String token = adminToken();
        mockMvc.perform(get("/api/v1/base/colleges").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(3));
        Map<String, Object> college = body("code", "IT_COLLEGE", "name", "集成测试学院", "description", "自动化测试新增");
        MvcResult created = mockMvc.perform(post("/api/v1/base/colleges").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json(college)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").isNumber())
                .andReturn();
        long newId = node(created).path("data").path("id").asLong();
        mockMvc.perform(get("/api/v1/base/colleges").param("keyword", "IT_COLLEGE").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].name").value("集成测试学院"));
        mockMvc.perform(post("/api/v1/base/colleges").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json(college)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40900))
                .andExpect(jsonPath("$.message").value("学院代码已存在"));
        mockMvc.perform(delete("/api/v1/base/colleges/1").header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("该学院下存在专业、教师或课程，不能删除"));
        mockMvc.perform(delete("/api/v1/base/colleges/" + newId).header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/base/colleges").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(3));
    }

    @Test
    @DisplayName("IT-ADMIN-09 新增课程返回主键，重复课程代码 409，非法课程性质 400，未知学院 404")
    void courseCreateValidation() throws Exception {
        String token = adminToken();
        Map<String, Object> course = body("code", "IT101", "name", "集成测试课程", "collegeId", 1,
                "credit", new BigDecimal("2.5"), "hours", 32, "courseType", "REQUIRED", "examType", "CLOSED_BOOK");
        mockMvc.perform(post("/api/v1/base/courses").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json(course)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").isNumber());
        mockMvc.perform(post("/api/v1/base/courses").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json(course)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("课程代码已存在"));
        mockMvc.perform(post("/api/v1/base/courses").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("code", "IT102", "name", "非法性质课程", "collegeId", 1,
                                "credit", new BigDecimal("2.0"), "hours", 32, "courseType", "OTHER", "examType", "CLOSED_BOOK"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000))
                .andExpect(jsonPath("$.message").value("课程性质不合法"));
        mockMvc.perform(post("/api/v1/base/courses").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body("code", "IT103", "name", "未知学院课程", "collegeId", 999,
                                "credit", new BigDecimal("2.0"), "hours", 32, "courseType", "REQUIRED", "examType", "CLOSED_BOOK"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));
    }

    @Test
    @DisplayName("IT-ADMIN-10 新增学期成功，重复学年学期 409，结束日期早于开始日期或学年倒置 400")
    void semesterCreateValidation() throws Exception {
        String token = adminToken();
        Map<String, Object> valid = semesterBody("2027-2028", 1, "集成测试学期", "2027-09-01", "2028-01-15");
        mockMvc.perform(post("/api/v1/base/semesters").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json(valid)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").isNumber());
        mockMvc.perform(get("/api/v1/base/semesters").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(4));
        mockMvc.perform(post("/api/v1/base/semesters").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json(valid)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40900))
                .andExpect(jsonPath("$.message").value("该学年学期已存在"));
        mockMvc.perform(post("/api/v1/base/semesters").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(semesterBody("2027-2028", 2, "日期倒置学期", "2028-03-01", "2028-01-15"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.message").value("学期结束日期必须晚于开始日期"));
        mockMvc.perform(post("/api/v1/base/semesters").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(semesterBody("2027-2026", 1, "学年倒置学期", "2027-09-01", "2028-01-15"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("学年结束年份必须晚于开始年份"));
    }

    @Test
    @DisplayName("IT-ADMIN-11 教学班列表按角色隔离：学生 403，教师仅见本人 4 个教学班，跨教师详情 403")
    void teachingClassListAndDetailAreIsolated() throws Exception {
        mockMvc.perform(get("/api/v1/teaching-classes").header("Authorization", bearer(student1Token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300))
                .andExpect(jsonPath("$.message").value("无权执行该操作"));
        MvcResult teacher = mockMvc.perform(get("/api/v1/teaching-classes").param("size", "50").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(4))
                .andExpect(jsonPath("$.data.records.length()").value(4))
                .andReturn();
        for (JsonNode row : node(teacher).path("data").path("records")) assertEquals(1, row.path("teacherId").asLong());
        mockMvc.perform(get("/api/v1/teaching-classes/1").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));
        mockMvc.perform(get("/api/v1/teaching-classes/4").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("无权查看该教学班"));
    }

    @Test
    @DisplayName("IT-ADMIN-12 新建教学班校验比例之和、关联班级数量/重复/不存在与重复代码")
    void teachingClassCreateValidation() throws Exception {
        String token = adminToken();
        long id = createTeachingClass(token, teachingClassBody("IT-TC-001", 80, "20", "30", "50", List.of(1L, 2L)));
        mockMvc.perform(get("/api/v1/teaching-classes/" + id).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.code").value("IT-TC-001"))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.studentCount").value(0))
                .andExpect(jsonPath("$.data.classIds.length()").value(2))
                .andExpect(jsonPath("$.data.classIds[0]").value(1))
                .andExpect(jsonPath("$.data.classIds[1]").value(2));

        mockMvc.perform(post("/api/v1/teaching-classes").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(teachingClassBody("IT-TC-BAD1", 80, "20", "20", "50", List.of(1L)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001))
                .andExpect(jsonPath("$.message").value("平时、期中、期末比例之和必须为 100%"));
        mockMvc.perform(post("/api/v1/teaching-classes").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(teachingClassBody("IT-TC-BAD2", 80, "20", "30", "50", List.of(1L, 2L, 3L, 4L, 5L)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("单个教学班最多关联 4 个行政班"));
        mockMvc.perform(post("/api/v1/teaching-classes").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(teachingClassBody("IT-TC-BAD3", 80, "20", "30", "50", List.of(1L, 1L)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("关联行政班不能重复"));
        mockMvc.perform(post("/api/v1/teaching-classes").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(teachingClassBody("IT-TC-BAD4", 80, "20", "30", "50", List.of(999L)))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("行政班不存在: 999"));
        mockMvc.perform(post("/api/v1/teaching-classes").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(teachingClassBody("IT-TC-001", 80, "20", "30", "50", List.of(1L)))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("教学班代码已存在"));
    }

    @Test
    @DisplayName("IT-ADMIN-13 教学班发布、关闭、删除规则与名单冻结")
    void publishGeneratesRosterAndDeleteRules() throws Exception {
        String token = adminToken();
        long id = createTeachingClass(token, teachingClassBody("IT-TC-PUB", 80, "20", "30", "50", List.of(1L, 2L)));
        mockMvc.perform(post("/api/v1/teaching-classes/" + id + "/publish").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.rosterCount").value(60));
        mockMvc.perform(get("/api/v1/teaching-classes/" + id + "/roster").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(60))
                .andExpect(jsonPath("$.data.records.length()").value(60));
        mockMvc.perform(post("/api/v1/teaching-classes/" + id + "/publish").header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40900))
                .andExpect(jsonPath("$.message").value("仅草稿教学班可以发布"));
        mockMvc.perform(delete("/api/v1/teaching-classes/" + id).header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("仅从未录入成绩的草稿教学班可以删除"));

        long draftId = createTeachingClass(token, teachingClassBody("IT-TC-DEL", 60, "20", "30", "50", List.of(1L)));
        mockMvc.perform(post("/api/v1/teaching-classes/" + draftId + "/close").header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("仅已发布教学班可以关闭"));
        mockMvc.perform(delete("/api/v1/teaching-classes/" + draftId).header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/teaching-classes/" + draftId).header("Authorization", bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400))
                .andExpect(jsonPath("$.message").value("教学班不存在"));

        mockMvc.perform(post("/api/v1/teaching-classes/33/close").header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("存在 30 条待审核成绩，不能关闭教学班"));
        mockMvc.perform(post("/api/v1/teaching-classes/" + id + "/close").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));
        mockMvc.perform(post("/api/v1/teaching-classes/" + id + "/close").header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("仅已发布教学班可以关闭"));
        mockMvc.perform(post("/api/v1/teaching-classes/" + id + "/roster").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body("studentId", 100))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("仅已发布教学班可以维护名单"));
        mockMvc.perform(delete("/api/v1/teaching-classes/" + id + "/roster/1").header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("仅已发布教学班可以维护名单"));
        mockMvc.perform(get("/api/v1/teaching-classes").param("status", "CLOSED").param("keyword", "IT-TC-PUB")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].status").value("CLOSED"));
    }

    @Test
    @DisplayName("IT-ADMIN-14 当前学期选课窗口关闭时，手工加选与退选均返回 409")
    void rosterManualOperationsRequireSelectWindow() throws Exception {
        String token = adminToken();
        long id = createTeachingClass(token, teachingClassBody("IT-TC-WIN", 80, "20", "30", "50", List.of(1L)));
        mockMvc.perform(post("/api/v1/teaching-classes/" + id + "/publish").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rosterCount").value(30));
        mockMvc.perform(post("/api/v1/teaching-classes/" + id + "/roster").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json(body("studentId", 100))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40900))
                .andExpect(jsonPath("$.message").value("当前不在选课/退选窗口内，不能手工加选"));
        mockMvc.perform(delete("/api/v1/teaching-classes/" + id + "/roster/1").header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("当前不在选课/退选窗口内，不能退选"));
    }
}