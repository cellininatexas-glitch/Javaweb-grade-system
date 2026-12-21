package com.gradesystem.grade.api;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("成绩变更申请、附件与审批接口集成测试")
class ChangeRequestApiIntegrationTest extends ApiIntegrationTestBase {

    private static final String TEACHER12 = "teacher12";
    private static final byte[] PDF_BYTES = ("%PDF-1.4\n"
            + "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n"
            + "2 0 obj\n<< /Type /Pages /Kids [] /Count 0 >>\nendobj\n"
            + "trailer\n<< /Root 1 0 R >>\n%%EOF\n").getBytes(StandardCharsets.UTF_8);

    private String teacher12Token() throws Exception {
        return token(TEACHER12, TEACHER_PASSWORD);
    }

    private MockMultipartHttpServletRequestBuilder applyBuilder(long scoreId, String token, String usual, String midterm, String fin, String reason) {
        return multipart("/api/v1/scores/{scoreId}/change-requests", scoreId)
                .param("newUsualScore", usual)
                .param("newMidtermScore", midterm)
                .param("newFinalScore", fin)
                .param("newMark", "NORMAL")
                .param("reason", reason)
                .header("Authorization", bearer(token));
    }

    private MockMultipartFile emptyAttachment() {
        return new MockMultipartFile("attachment", "", "application/octet-stream", new byte[0]);
    }

    @Test
    @DisplayName("IT-CHANGE-01 变更申请详情按申请人或任课教师隔离，跨教师访问返回 403")
    void detailVisibilityFollowsTeacherAndApplicant() throws Exception {
        mockMvc.perform(get("/api/v1/change-requests/2").header("Authorization", bearer(teacher2Token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));
        mockMvc.perform(get("/api/v1/change-requests/2").header("Authorization", bearer(teacher12Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(2))
                .andExpect(jsonPath("$.data.teacherId").value(12))
                .andExpect(jsonPath("$.data.applicantId").value(13))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
        mockMvc.perform(get("/api/v1/change-requests/2").header("Authorization", bearer(adminToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(2));
        mockMvc.perform(get("/api/v1/change-requests/1").header("Authorization", bearer(teacher2Token())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/change-requests/1").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.applicantId").value(2));
    }

    @Test
    @DisplayName("IT-CHANGE-02 变更申请列表按角色数据范围收敛")
    void listScopeRespectsRole() throws Exception {
        mockMvc.perform(get("/api/v1/change-requests").param("size", "100").header("Authorization", bearer(adminToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(5));
        mockMvc.perform(get("/api/v1/change-requests").param("size", "100").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2));
        mockMvc.perform(get("/api/v1/change-requests").param("size", "100").header("Authorization", bearer(teacher2Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].id").value(4));
        mockMvc.perform(get("/api/v1/change-requests").param("size", "100").header("Authorization", bearer(teacher12Token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.records[0].id").value(2));
        mockMvc.perform(get("/api/v1/change-requests").header("Authorization", bearer(student1Token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));
    }

    @Test
    @DisplayName("IT-CHANGE-03 管理员审批申请 2 后成绩 1219 更新为 75.56，重复审批返回 409")
    void adminApprovesPendingChangeOnce() throws Exception {
        String admin = adminToken();
        mockMvc.perform(post("/api/v1/change-requests/2/approve")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("comment", "材料属实，同意变更"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        JsonNode score = node(mockMvc.perform(get("/api/v1/scores/1219").header("Authorization", bearer(admin)))
                .andExpect(status().isOk()).andReturn()).path("data");
        assertEquals(0, new BigDecimal("75.56").compareTo(score.path("totalScore").decimalValue()));
        assertEquals(0, new BigDecimal("81.71").compareTo(score.path("finalScore").decimalValue()));
        assertEquals("APPROVED", score.path("status").asText());
        assertEquals(5, score.path("version").asInt());

        mockMvc.perform(get("/api/v1/change-requests/2").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.reviewComment").value("材料属实，同意变更"));

        mockMvc.perform(post("/api/v1/change-requests/2/approve")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("该申请已处理，不能重复审批"));

        mockMvc.perform(get("/api/v1/logs/audit").param("action", "CHANGE_APPROVE").param("size", "100")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.records[0].scoreId").value(1219))
                .andExpect(jsonPath("$.data.records[0].action").value("CHANGE_APPROVE"));
    }

    @Test
    @DisplayName("IT-CHANGE-04 驳回申请必须填写原因，驳回后成绩不生效且不可重复处理")
    void adminRejectsPendingChangeWithReason() throws Exception {
        String admin = adminToken();
        mockMvc.perform(post("/api/v1/change-requests/1/reject")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("reason", "   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
        mockMvc.perform(get("/api/v1/change-requests/1").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        mockMvc.perform(post("/api/v1/change-requests/1/reject")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("reason", "佐证材料不完整，退回补充"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(get("/api/v1/change-requests/1").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.reviewComment").value("佐证材料不完整，退回补充"));

        JsonNode score = node(mockMvc.perform(get("/api/v1/scores/541").header("Authorization", bearer(teacher1Token())))
                .andExpect(status().isOk()).andReturn()).path("data");
        assertEquals(0, new BigDecimal("73.75").compareTo(score.path("totalScore").decimalValue()));
        assertEquals(4, score.path("version").asInt());

        mockMvc.perform(post("/api/v1/change-requests/1/reject")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("reason", "再次驳回"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("该申请已处理，不能重复审批"));
    }

    @Test
    @DisplayName("IT-CHANGE-05 教师为成绩 1 上传 PDF 发起申请，总评 76.45 且管理员可下载原附件")
    void teacherAppliesWithPdfAttachmentAndAdminDownloadsIt() throws Exception {
        String teacher = teacher1Token();
        MvcResult created = mockMvc.perform(applyBuilder(1, teacher, "73.08", "72.63", "80", "期末成绩录入漏登，申请更正")
                        .file(new MockMultipartFile("attachment", "成绩更正证明.pdf", "application/pdf", PDF_BYTES)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andReturn();
        long newId = node(created).path("data").path("id").asLong();
        assertTrue(newId > 5);

        String admin = adminToken();
        JsonNode detail = node(mockMvc.perform(get("/api/v1/change-requests/" + newId).header("Authorization", bearer(admin)))
                .andExpect(status().isOk()).andReturn()).path("data");
        assertEquals(0, new BigDecimal("69.67").compareTo(detail.path("oldTotalScore").decimalValue()));
        assertEquals(0, new BigDecimal("76.45").compareTo(detail.path("newTotalScore").decimalValue()));
        assertEquals("成绩更正证明.pdf", detail.path("attachmentName").asText());
        assertEquals(2, detail.path("applicantId").asLong());
        assertEquals(1, detail.path("teacherId").asLong());

        MvcResult download = mockMvc.perform(get("/api/v1/change-requests/" + newId + "/attachment")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")))
                .andReturn();
        assertArrayEquals(PDF_BYTES, download.getResponse().getContentAsByteArray());

        mockMvc.perform(get("/api/v1/logs/audit").param("action", "CHANGE_APPLY").param("size", "100")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(6));
    }

    @Test
    @DisplayName("IT-CHANGE-06 伪造文件头或不支持的附件被拒绝且不生成申请")
    void forgedAttachmentHeaderIsRejected() throws Exception {
        String teacher = teacher1Token();
        byte[] fakePdf = "这是一段伪装成 PDF 的纯文本内容".getBytes(StandardCharsets.UTF_8);
        mockMvc.perform(applyBuilder(1, teacher, "73.08", "72.63", "80", "上传非法附件测试")
                        .file(new MockMultipartFile("attachment", "fake.pdf", "application/pdf", fakePdf)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("附件仅支持 PDF、PNG、JPG 文件，且文件内容须与格式一致"));

        mockMvc.perform(applyBuilder(1, teacher, "73.08", "72.63", "80", "上传 exe 附件测试")
                        .file(new MockMultipartFile("attachment", "virus.exe", "application/octet-stream", new byte[]{0x4d, 0x5a, 0x00, 0x01})))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("附件仅支持 PDF、PNG、JPG 文件，且文件内容须与格式一致"));

        mockMvc.perform(get("/api/v1/change-requests").param("teachingClassId", "1").param("status", "PENDING").param("size", "100")
                        .header("Authorization", bearer(adminToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    @DisplayName("IT-CHANGE-07 同一成绩已有待审申请、新成绩未变化或成绩未通过时均不能再次发起")
    void duplicateOrInvalidApplicationIsRejected() throws Exception {
        String teacher = teacher1Token();
        mockMvc.perform(applyBuilder(541, teacher, "74.00", "75.00", "80.00", "重复申请")
                        .file(emptyAttachment()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("该成绩已有待审批的变更申请"));
        mockMvc.perform(applyBuilder(1, teacher, "73.08", "72.63", "66.44", "原样提交")
                        .file(emptyAttachment()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("新成绩与原成绩完全相同，无需申请变更"));
        mockMvc.perform(applyBuilder(1021, teacher, "80.00", "80.00", "80.00", "草稿成绩申请变更")
                        .file(emptyAttachment()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("仅已审核通过的成绩可以发起变更申请"));
    }

    @Test
    @DisplayName("IT-CHANGE-08 学生、管理员不能发起申请，非任课教师不能对他人教学班发起申请")
    void applyRequiresOwnTeacherRole() throws Exception {
        mockMvc.perform(applyBuilder(1, student1Token(), "73.08", "72.63", "80", "学生尝试发起")
                        .file(emptyAttachment()))
                .andExpect(status().isForbidden());
        mockMvc.perform(applyBuilder(1, adminToken(), "73.08", "72.63", "80", "管理员尝试发起")
                        .file(emptyAttachment()))
                .andExpect(status().isForbidden());
        mockMvc.perform(applyBuilder(1, teacher2Token(), "73.08", "72.63", "80", "跨教学班发起")
                        .file(emptyAttachment()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("只能对本人教学班成绩发起变更申请"));
        mockMvc.perform(post("/api/v1/change-requests/2/approve")
                        .header("Authorization", bearer(teacher12Token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("IT-CHANGE-09 种子申请附件文件不存在时返回 404，且无权教师不能下载")
    void missingSeedAttachmentReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/change-requests/1/attachment").header("Authorization", bearer(adminToken())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400));
        mockMvc.perform(get("/api/v1/change-requests/1/attachment").header("Authorization", bearer(teacher2Token())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/change-requests/99999/attachment").header("Authorization", bearer(adminToken())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("成绩变更申请不存在"));
    }
}