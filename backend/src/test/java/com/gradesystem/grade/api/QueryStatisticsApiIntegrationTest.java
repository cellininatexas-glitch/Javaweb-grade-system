package com.gradesystem.grade.api;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("成绩查询、统计分析、导出与统一错误响应接口集成测试")
class QueryStatisticsApiIntegrationTest extends ApiIntegrationTestBase {

    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private void assertDecimal(String expected, JsonNode actual) {
        assertNotNull(actual, "缺少数值字段");
        assertTrue(actual.isNumber(), "字段不是数值: " + actual);
        assertEquals(0, new BigDecimal(expected).compareTo(actual.decimalValue()), "期望 " + expected + " 实际 " + actual);
    }

    private Map<String, Integer> countBy(JsonNode array, String nameField, String valueField) {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (JsonNode n : array) result.put(n.path(nameField).asText(), n.path(valueField).asInt());
        return result;
    }

    private void assertXlsx(MvcResult result) {
        assertEquals(XLSX, result.getResponse().getContentType());
        assertTrue(result.getResponse().getHeader("Content-Disposition").startsWith("attachment;"));
        byte[] bytes = result.getResponse().getContentAsByteArray();
        assertTrue(bytes.length > 2, "导出文件为空");
        assertEquals('P', bytes[0]);
        assertEquals('K', bytes[1]);
    }

    @Test
    @DisplayName("IT-QUERY-01 教师成绩列表仅含本人 4 个教学班共 168 条，学生仅见本人 10 条已通过成绩")
    void scoreSearchIsScopedByRole() throws Exception {
        Set<String> ownClasses = Set.of("20252026-1-SE101-01", "20252026-2-SE102-15", "20262027-1-SE102-29", "20262027-1-SE201-30");
        MvcResult teacher = mockMvc.perform(get("/api/v1/scores").param("size", "100").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(168))
                .andReturn();
        JsonNode teacherRows = node(teacher).path("data").path("records");
        assertEquals(100, teacherRows.size());
        for (JsonNode row : teacherRows) {
            assertTrue(ownClasses.contains(row.path("teachingClassCode").asText()), "出现非本人教学班: " + row.path("teachingClassCode").asText());
            assertEquals(1, row.path("teacherId").asLong());
        }

        MvcResult student = mockMvc.perform(get("/api/v1/scores/my").header("Authorization", bearer(student1Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(10))
                .andReturn();
        JsonNode studentRows = node(student).path("data").path("records");
        assertEquals(10, studentRows.size());
        for (JsonNode row : studentRows) {
            assertEquals("APPROVED", row.path("status").asText());
            assertEquals("2023010101", row.path("studentNo").asText());
            assertEquals(1, row.path("studentId").asLong());
        }
    }

    @Test
    @DisplayName("IT-QUERY-02 成绩详情按角色隔离：学生与无关教师返回 403，任课教师与管理员可读取")
    void scoreDetailIsIsolated() throws Exception {
        mockMvc.perform(get("/api/v1/scores/1219").header("Authorization", bearer(student1Token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300))
                .andExpect(jsonPath("$.message").value("无权访问该成绩或成绩不存在"));
        mockMvc.perform(get("/api/v1/scores/1219").header("Authorization", bearer(teacher2Token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("无权访问该成绩或成绩不存在"));
        mockMvc.perform(get("/api/v1/scores/1219").header("Authorization", bearer(token("teacher12", TEACHER_PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1219))
                .andExpect(jsonPath("$.data.teacherId").value(12))
                .andExpect(jsonPath("$.data.studentId").value(61));
        mockMvc.perform(get("/api/v1/scores/1219").header("Authorization", bearer(adminToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1219))
                .andExpect(jsonPath("$.data.status").value("APPROVED"));
    }

    @Test
    @DisplayName("IT-QUERY-03 SQL 注入式关键字按参数绑定处理，不会泄露全表")
    void injectionKeywordIsParameterized() throws Exception {
        String token = adminToken();
        mockMvc.perform(get("/api/v1/scores").param("keyword", "' OR '1'='1").param("size", "100").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0))
                .andExpect(jsonPath("$.data.records.length()").value(0));
        mockMvc.perform(get("/api/v1/scores").param("keyword", "1' OR 1=1 -- ").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/api/v1/scores").param("keyword", "2023010101").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(12));
    }

    @Test
    @DisplayName("IT-QUERY-04 分页越界被夹紧，未知排序字段安全回退为成绩主键升序")
    void paginationClampAndSortWhitelist() throws Exception {
        String token = adminToken();
        mockMvc.perform(get("/api/v1/scores").param("page", "0").param("size", "1000").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(100))
                .andExpect(jsonPath("$.data.total").value(1428))
                .andExpect(jsonPath("$.data.records.length()").value(100));
        MvcResult asc = mockMvc.perform(get("/api/v1/scores").param("page", "1").param("size", "5")
                        .param("sortBy", "id; DROP TABLE score;--").param("sortDir", "asc")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode rows = node(asc).path("data").path("records");
        assertEquals(5, rows.size());
        assertEquals(1, rows.get(0).path("id").asLong());
        assertTrue(rows.get(0).path("id").asLong() < rows.get(1).path("id").asLong());
        mockMvc.perform(get("/api/v1/scores").param("page", "-3").param("size", "-5").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(1))
                .andExpect(jsonPath("$.data.records.length()").value(1));
    }

    @Test
    @DisplayName("IT-QUERY-05 首页概览按管理员、教师、学生三种角色返回各自口径数据")
    void overviewMatchesRoleScope() throws Exception {
        MvcResult admin = mockMvc.perform(get("/api/v1/statistics/overview").header("Authorization", bearer(adminToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("ADMIN"))
                .andExpect(jsonPath("$.data.studentCount").value(240))
                .andExpect(jsonPath("$.data.teacherCount").value(18))
                .andExpect(jsonPath("$.data.courseCount").value(20))
                .andExpect(jsonPath("$.data.classCount").value(8))
                .andExpect(jsonPath("$.data.teachingClassCount").value(40))
                .andExpect(jsonPath("$.data.pendingReviewCount").value(2))
                .andExpect(jsonPath("$.data.pendingChangeCount").value(2))
                .andExpect(jsonPath("$.data.approvedScoreCount").value(1260))
                .andExpect(jsonPath("$.data.currentSemesterCount").value(1))
                .andReturn();
        assertEquals("ADMIN", node(admin).path("data").path("role").asText());

        mockMvc.perform(get("/api/v1/statistics/overview").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("TEACHER"))
                .andExpect(jsonPath("$.data.teachingClassCount").value(4))
                .andExpect(jsonPath("$.data.draftClassCount").value(2))
                .andExpect(jsonPath("$.data.studentCount").value(60))
                .andExpect(jsonPath("$.data.submittedScoreCount").value(90))
                .andExpect(jsonPath("$.data.approvedScoreCount").value(90))
                .andExpect(jsonPath("$.data.pendingChangeCount").value(1));

        mockMvc.perform(get("/api/v1/statistics/overview").header("Authorization", bearer(student1Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("STUDENT"))
                .andExpect(jsonPath("$.data.courseCount").value(10))
                .andExpect(jsonPath("$.data.scoredCourseCount").value(10))
                .andExpect(jsonPath("$.data.passCount").value(10))
                .andExpect(jsonPath("$.data.countForPass").value(10))
                .andExpect(jsonPath("$.data.averageScore").value(78.27))
                .andExpect(jsonPath("$.data.passRate").value(100.0));
    }

    @Test
    @DisplayName("IT-QUERY-06 管理员全局成绩分析：1260 条已通过、1240 条计入统计、缓考 20 条被排除")
    void adminAnalysisMatchesSeedData() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/statistics/analysis").header("Authorization", bearer(adminToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.studentCount").value(1260))
                .andExpect(jsonPath("$.data.counted").value(1240))
                .andExpect(jsonPath("$.data.excludedDeferred").value(20))
                .andExpect(jsonPath("$.data.passCount").value(1100))
                .andExpect(jsonPath("$.data.excellentCount").value(125))
                .andReturn();
        JsonNode data = node(result).path("data");
        assertDecimal("72.90", data.path("average"));
        assertDecimal("0", data.path("min"));
        assertDecimal("99.24", data.path("max"));
        int[] expectedBins = {140, 321, 342, 312, 125};
        JsonNode bins = data.path("bins");
        assertEquals(5, bins.size());
        for (int i = 0; i < expectedBins.length; i++) assertEquals(expectedBins[i], bins.get(i).path("count").asInt(), "分段 " + i);
        Map<String, Integer> marks = countBy(data.path("marks"), "name", "value");
        assertEquals(1202, marks.get("正常"));
        assertEquals(20, marks.get("缺考"));
        assertEquals(20, marks.get("缓考"));
        assertEquals(18, marks.get("作弊"));
    }

    @Test
    @DisplayName("IT-QUERY-07 教师查询分析仅统计本人 90 条已通过成绩，不受全局数据影响")
    void teacherAnalysisIsScopedToOwnClasses() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/statistics/analysis").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.studentCount").value(90))
                .andExpect(jsonPath("$.data.counted").value(90))
                .andExpect(jsonPath("$.data.excludedDeferred").value(0))
                .andExpect(jsonPath("$.data.passCount").value(76))
                .andExpect(jsonPath("$.data.excellentCount").value(7))
                .andReturn();
        JsonNode data = node(result).path("data");
        assertDecimal("72.23", data.path("average"));
        assertDecimal("0", data.path("min"));
        assertDecimal("92.94", data.path("max"));
        int[] expectedBins = {14, 15, 32, 22, 7};
        for (int i = 0; i < expectedBins.length; i++) assertEquals(expectedBins[i], data.path("bins").get(i).path("count").asInt(), "分段 " + i);
        Map<String, Integer> marks = countBy(data.path("marks"), "name", "value");
        assertEquals(87, marks.get("正常"));
        assertEquals(1, marks.get("缺考"));
        assertEquals(0, marks.get("缓考"));
        assertEquals(2, marks.get("作弊"));
    }

    @Test
    @DisplayName("IT-QUERY-08 学生查询分析仅包含本人 10 条已通过成绩")
    void studentAnalysisIsScopedToSelf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/statistics/analysis").header("Authorization", bearer(student1Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.studentCount").value(10))
                .andExpect(jsonPath("$.data.counted").value(10))
                .andExpect(jsonPath("$.data.excludedDeferred").value(0))
                .andExpect(jsonPath("$.data.passCount").value(10))
                .andExpect(jsonPath("$.data.excellentCount").value(2))
                .andReturn();
        JsonNode data = node(result).path("data");
        assertDecimal("78.27", data.path("average"));
        assertDecimal("62.70", data.path("min"));
        assertDecimal("91.31", data.path("max"));
        int[] expectedBins = {0, 2, 4, 2, 2};
        for (int i = 0; i < expectedBins.length; i++) assertEquals(expectedBins[i], data.path("bins").get(i).path("count").asInt(), "分段 " + i);
        Map<String, Integer> marks = countBy(data.path("marks"), "name", "value");
        assertEquals(10, marks.get("正常"));
        assertEquals(0, marks.get("缺考"));
        assertEquals(0, marks.get("缓考"));
        assertEquals(0, marks.get("作弊"));
    }

    @Test
    @DisplayName("IT-QUERY-09 教学班排名按角色与筛选条件收敛，并按平均分降序排列")
    void rankingIsScopedAndSorted() throws Exception {
        MvcResult t1 = mockMvc.perform(get("/api/v1/statistics/ranking").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andReturn();
        JsonNode rows = node(t1).path("data");
        assertEquals(1, rows.get(0).path("teachingClassId").asLong());
        assertEquals(60, rows.get(0).path("studentCount").asInt());
        assertDecimal("72.37", rows.get(0).path("avgScore"));
        assertEquals(15, rows.get(1).path("teachingClassId").asLong());
        assertEquals(30, rows.get(1).path("studentCount").asInt());
        assertDecimal("71.96", rows.get(1).path("avgScore"));

        MvcResult t2 = mockMvc.perform(get("/api/v1/statistics/ranking").header("Authorization", bearer(teacher2Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andReturn();
        JsonNode rows2 = node(t2).path("data");
        assertEquals(4, rows2.get(0).path("teachingClassId").asLong());
        assertEquals(29, rows2.get(0).path("studentCount").asInt());
        assertDecimal("75.35", rows2.get(0).path("avgScore"));
        assertEquals(16, rows2.get(1).path("teachingClassId").asLong());
        assertEquals(59, rows2.get(1).path("studentCount").asInt());
        assertDecimal("72.62", rows2.get(1).path("avgScore"));

        String admin = adminToken();
        MvcResult all = mockMvc.perform(get("/api/v1/statistics/ranking").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(35))
                .andReturn();
        JsonNode allRows = node(all).path("data");
        assertTrue(allRows.get(0).path("avgScore").decimalValue().compareTo(allRows.get(allRows.size() - 1).path("avgScore").decimalValue()) >= 0);

        mockMvc.perform(get("/api/v1/statistics/ranking").param("teacherId", "1").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].teachingClassId").value(1));
    }

    @Test
    @DisplayName("IT-QUERY-10 学期趋势返回三个学期，按非空总评人数统计且平均分与及格率正确")
    void trendCoversThreeSemesters() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/statistics/trend").header("Authorization", bearer(adminToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andReturn();
        JsonNode rows = node(result).path("data");
        String[] names = {"2025-2026学年第一学期", "2025-2026学年第二学期", "2026-2027学年第一学期"};
        int[] counts = {532, 471, 237};
        String[] averages = {"73.79", "72.43", "71.85"};
        double[] passRates = {89.5, 88.5, 87.3};
        double[] excellentRates = {9.0, 10.6, 11.4};
        for (int i = 0; i < 3; i++) {
            JsonNode row = rows.get(i);
            assertEquals(i + 1, row.path("semesterId").asLong());
            assertEquals(names[i], row.path("semesterName").asText());
            assertEquals(counts[i], row.path("studentCount").asInt());
            assertDecimal(averages[i], row.path("avgScore"));
            assertEquals(passRates[i], row.path("passRate").asDouble(), 0.001);
            assertEquals(excellentRates[i], row.path("excellentRate").asDouble(), 0.001);
        }
    }

    @Test
    @DisplayName("IT-QUERY-11 学生本人 GPA 汇总返回 10 门课程、32.5 学分、加权平均 78.57、GPA 2.79")
    void studentGpaSummary() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/scores/my/summary").header("Authorization", bearer(student1Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.courseCount").value(10))
                .andExpect(jsonPath("$.data.items.length()").value(10))
                .andReturn();
        JsonNode data = node(result).path("data");
        assertDecimal("32.5", data.path("earnedCredits"));
        assertDecimal("78.57", data.path("weightedAverage"));
        assertDecimal("2.79", data.path("gpa"));

        mockMvc.perform(get("/api/v1/scores/my/summary").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300))
                .andExpect(jsonPath("$.message").value("仅学生可查看本人 GPA 汇总"));
    }

    @Test
    @DisplayName("IT-QUERY-12 成绩明细、个人成绩单与统计报表导出均为合法 XLSX，非学生不能导出个人成绩单")
    void exportsAreXlsxFiles() throws Exception {
        assertXlsx(mockMvc.perform(get("/api/v1/scores/export").header("Authorization", bearer(adminToken()))).andExpect(status().isOk()).andReturn());
        assertXlsx(mockMvc.perform(get("/api/v1/scores/export").header("Authorization", bearer(teacher1Token()))).andExpect(status().isOk()).andReturn());
        assertXlsx(mockMvc.perform(get("/api/v1/scores/export").header("Authorization", bearer(student1Token()))).andExpect(status().isOk()).andReturn());
        assertXlsx(mockMvc.perform(get("/api/v1/scores/my/export").header("Authorization", bearer(student1Token()))).andExpect(status().isOk()).andReturn());
        assertXlsx(mockMvc.perform(get("/api/v1/statistics/export").header("Authorization", bearer(adminToken()))).andExpect(status().isOk()).andReturn());

        mockMvc.perform(get("/api/v1/scores/my/export").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("仅学生可导出本人成绩单"));
    }

    @Test
    @DisplayName("IT-QUERY-13 非法 JSON、未知路径、错误方法与错误媒体类型分别返回 400/404/405/415 统一错误码")
    void malformedRequestsReturnUnifiedErrors() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{not-valid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000))
                .andExpect(jsonPath("$.data").doesNotExist());
        String admin = adminToken();
        mockMvc.perform(get("/api/v1/not-exists-endpoint").header("Authorization", bearer(admin)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400))
                .andExpect(jsonPath("$.message").value("请求的接口或资源不存在"));
        mockMvc.perform(post("/api/v1/statistics/overview").header("Authorization", bearer(admin)))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value(40500))
                .andExpect(jsonPath("$.message").value("不支持的请求方法"));
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.TEXT_PLAIN).content("username=admin&password=x"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value(41500))
                .andExpect(jsonPath("$.message").value("不支持的请求内容类型"));
    }

    @Test
    @DisplayName("IT-QUERY-14 未登录访问返回 401 精简 JSON（仅 code/message/data 三个字段，无 timestamp）")
    void unauthenticatedResponseIsCompact() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40100))
                .andExpect(jsonPath("$.message").value("未登录或登录已过期，请重新登录"))
                .andReturn();
        JsonNode body = node(result);
        assertFalse(body.has("timestamp"), "安全过滤器响应不应包含 timestamp");
        assertEquals(3, body.size());
        assertTrue(body.has("data"));
        assertTrue(body.path("data").isNull());

        mockMvc.perform(get("/api/v1/system/users").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));
    }
}