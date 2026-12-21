package com.gradesystem.grade.api;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("成绩录入、提交与审核流程接口集成测试")
class ScoreWorkflowApiIntegrationTest extends ApiIntegrationTestBase {

    private Map<String, Object> item(long studentId, String usual, String midterm, String fin, String mark, Integer version) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("studentId", studentId);
        item.put("usualScore", usual == null ? null : new BigDecimal(usual));
        item.put("midtermScore", midterm == null ? null : new BigDecimal(midterm));
        item.put("finalScore", fin == null ? null : new BigDecimal(fin));
        item.put("mark", mark);
        item.put("version", version);
        return item;
    }

    private String batch(Map<String, Object>... items) throws Exception {
        return json(Map.of("scores", List.of(items)));
    }

    @Test
    @DisplayName("IT-SCORE-01 教师录入页返回 TC29 的 60 人名单、48 条已录与 12 人缺失")
    void entryReturnsRosterAndMissingCounts() throws Exception {
        mockMvc.perform(get("/api/v1/scores/entry/29").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rosterCount").value(60))
                .andExpect(jsonPath("$.data.enteredCount").value(48))
                .andExpect(jsonPath("$.data.missingCount").value(12))
                .andExpect(jsonPath("$.data.rows.length()").value(60))
                .andExpect(jsonPath("$.data.entryWindowOpen").value(true))
                .andExpect(jsonPath("$.data.editable").value(true));
    }

    @Test
    @DisplayName("IT-SCORE-02 保存缺失的第 49 号学生后已录人数增至 49")
    void savingMissingRosterStudentWorks() throws Exception {
        String token = teacher1Token();
        mockMvc.perform(put("/api/v1/scores/entry/29")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batch(item(49, "80", "80", "80", "NORMAL", null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.saved").value(1));
        mockMvc.perform(get("/api/v1/scores/entry/29").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enteredCount").value(49))
                .andExpect(jsonPath("$.data.missingCount").value(11));
    }

    @Test
    @DisplayName("IT-SCORE-03 保存已有草稿按 20/30/50 计算总评并递增版本")
    void savingExistingDraftComputesTotalAndVersion() throws Exception {
        String token = teacher1Token();
        mockMvc.perform(put("/api/v1/scores/entry/29")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batch(item(1, "91", "92", "93", "NORMAL", 3))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.saved").value(1));
        JsonNode score = node(mockMvc.perform(get("/api/v1/scores/1021").header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andReturn()).path("data");
        assertEquals(0, new BigDecimal("92.30").compareTo(score.path("totalScore").decimalValue()));
        assertEquals("NORMAL", score.path("mark").asText());
        assertEquals(4, score.path("version").asInt());
    }

    @Test
    @DisplayName("IT-SCORE-04 乐观锁版本不一致时返回 409 且不覆盖成绩")
    void staleVersionIsRejected() throws Exception {
        String token = teacher1Token();
        mockMvc.perform(put("/api/v1/scores/entry/29")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batch(item(1, "90", "90", "90", "NORMAL", 999))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("成绩已被其他会话修改，请刷新后重试"));
    }

    @Test
    @DisplayName("IT-SCORE-05 为非名单学生录入成绩返回 403")
    void nonRosterStudentIsForbidden() throws Exception {
        mockMvc.perform(put("/api/v1/scores/entry/29")
                        .header("Authorization", bearer(teacher1Token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batch(item(61, "80", "80", "80", "NORMAL", null))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("学生不在该教学班名单中，禁止录入"));
    }

    @Test
    @DisplayName("IT-SCORE-06 名单缺失 12 人时提交审核返回 400")
    void incompleteRosterCannotBeSubmitted() throws Exception {
        mockMvc.perform(post("/api/v1/scores/entry/29/submit").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("尚有 12 名学生未录入成绩，不能提交"));
    }

    @Test
    @DisplayName("IT-SCORE-07 已退回教学班保存草稿会自动重开并允许重新提交")
    void rejectedScoresReopenOnSaveAndCanBeResubmitted() throws Exception {
        String token = teacher1Token();
        mockMvc.perform(put("/api/v1/scores/entry/30")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batch(item(1, "82", "84", "86", "NORMAL", 4))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.saved").value(1));
        mockMvc.perform(post("/api/v1/scores/entry/30/submit").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.submitted").value(30));
    }

    @Test
    @DisplayName("IT-SCORE-08 空成绩列表与不合法成绩标记由参数校验返回 400")
    void invalidScorePayloadIsRejected() throws Exception {
        String token = teacher1Token();
        mockMvc.perform(put("/api/v1/scores/entry/29")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("scores", List.of()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
        mockMvc.perform(put("/api/v1/scores/entry/29")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batch(item(49, "101", "80", "80", "PASS", null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
    }

    @Test
    @DisplayName("IT-SCORE-09 非任课教师与管理员均不能使用教师录入接口")
    void entryRequiresOwnTeacher() throws Exception {
        mockMvc.perform(get("/api/v1/scores/entry/16").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/scores/entry/29").header("Authorization", bearer(adminToken())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("IT-SCORE-10 历史学期已关闭窗口时不能保存或提交成绩")
    void closedEntryWindowIsRejected() throws Exception {
        String token = teacher1Token();
        mockMvc.perform(put("/api/v1/scores/entry/1")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batch(item(1, "90", "90", "90", "NORMAL", 4))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("当前不在成绩录入窗口内，不能保存"));
        mockMvc.perform(post("/api/v1/scores/entry/1/submit").header("Authorization", bearer(token)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("IT-SCORE-11 管理员审核通过 TC33 后重复审核返回 409")
    void adminApprovesSubmittedClassOnce() throws Exception {
        String admin = adminToken();
        mockMvc.perform(post("/api/v1/scores/review/33/approve")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("comment", "复核无误"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        mockMvc.perform(post("/api/v1/scores/review/33/approve")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("IT-SCORE-12 管理员退回 TC33 后成绩状态变为 REJECTED 且必须填写原因")
    void adminRejectsSubmittedClassWithReason() throws Exception {
        String admin = adminToken();
        mockMvc.perform(post("/api/v1/scores/review/33/reject")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("reason", "请核对缓考学生材料"))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/scores?teachingClassId=33&size=100").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.records[0].status").value("REJECTED"));
        mockMvc.perform(post("/api/v1/scores/review/33/reject")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("reason", " "))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("IT-SCORE-13 教师不能审核成绩，待审核列表只含已提交教学班")
    void reviewEndpointsAreAdminOnly() throws Exception {
        mockMvc.perform(get("/api/v1/scores/review/pending").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/scores/review/pending").param("size", "100")
                        .header("Authorization", bearer(adminToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.records[0].id").isNumber());
    }
}