package com.gradesystem.grade.service;

import com.gradesystem.grade.common.BusinessException;
import com.gradesystem.grade.common.PageResult;
import com.gradesystem.grade.dto.ChangeDtos.*;
import com.gradesystem.grade.mapper.CustomSqlMapper;
import com.gradesystem.grade.mapper.DynamicSqlMapper;
import com.gradesystem.grade.mapper.QuerySpec;
import com.gradesystem.grade.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ChangeRequestService {
    private static final long MAX_FILE = 5L * 1024 * 1024;
    private final CustomSqlMapper custom;
    private final DynamicSqlMapper mapper;
    @Value("${app.upload-dir:./uploads}") private String uploadDir;

    private static final String SELECT = "cr.id,cr.score_id AS scoreId,cr.teaching_class_id AS teachingClassId,tc.code AS teachingClassCode,tc.teacher_id AS teacherId,cr.student_id AS studentId,st.student_no AS studentNo,st.name AS studentName,co.code AS courseCode,co.name AS courseName,cr.applicant_id AS applicantId,cr.applicant_name AS applicantName,cr.old_usual_score AS oldUsualScore,cr.old_midterm_score AS oldMidtermScore,cr.old_final_score AS oldFinalScore,cr.old_total_score AS oldTotalScore,cr.old_mark AS oldMark,cr.new_usual_score AS newUsualScore,cr.new_midterm_score AS newMidtermScore,cr.new_final_score AS newFinalScore,cr.new_total_score AS newTotalScore,cr.new_mark AS newMark,cr.reason,cr.attachment_name AS attachmentName,cr.status,cr.review_comment AS reviewComment,cr.reviewer_name AS reviewerName,cr.reviewed_at AS reviewedAt,cr.created_at AS createdAt";
    private static final String FROM = "score_change_request cr JOIN teaching_class tc ON tc.id=cr.teaching_class_id JOIN student st ON st.id=cr.student_id JOIN course co ON co.id=tc.course_id";

    public PageResult<Map<String, Object>> list(LoginUser u, int page, int size, String status, String keyword, Long semesterId, Long tcId, Long studentId) {
        int p = Math.max(1, page), s = Math.min(100, Math.max(1, size));
        QuerySpec q = QuerySpec.of(SELECT, FROM);
        if ("TEACHER".equals(u.userType())) q.and("(cr.applicant_id = ? OR tc.teacher_id = ?)", u.id(), requireTeacherId(u));
        else if ("STUDENT".equals(u.userType())) q.and("cr.student_id = ?", requireStudentId(u));
        else if (!"ADMIN".equals(u.userType())) throw BusinessException.forbidden("无权限查看成绩变更申请");
        if (status != null && !status.isBlank()) {
            if (!Set.of("PENDING", "APPROVED", "REJECTED").contains(status)) throw new BusinessException("变更申请状态不合法");
            q.and("cr.status = ?", status);
        }
        if (keyword != null && !keyword.isBlank()) {
            String k = "%" + keyword.trim() + "%";
            q.and("(st.student_no LIKE ? OR st.name LIKE ? OR co.name LIKE ? OR tc.code LIKE ?)", k, k, k, k);
        }
        if (semesterId != null) q.and("tc.semester_id = ?", semesterId);
        if (tcId != null) q.and("cr.teaching_class_id = ?", tcId);
        if (studentId != null && !"STUDENT".equals(u.userType())) q.and("cr.student_id = ?", studentId);
        q.order("CASE cr.status WHEN 'PENDING' THEN 0 ELSE 1 END,cr.created_at DESC,cr.id DESC").page(p, s);
        return PageResult.of(mapper.selectList(q), mapper.count(q), p, s);
    }

    public Map<String, Object> detail(LoginUser u, long id) {
        QuerySpec q = QuerySpec.of(SELECT, FROM).and("cr.id = ?", id).unpaged(1);
        List<Map<String, Object>> rows = mapper.selectList(q);
        if (rows.isEmpty()) throw BusinessException.notFound("成绩变更申请不存在");
        Map<String, Object> row = rows.get(0);
        assertVisible(u, row);
        return row;
    }

    @Transactional
    public Map<String, Object> apply(LoginUser u, long scoreId, ChangeApplyRequest req, MultipartFile attachment) {
        if (!"TEACHER".equals(u.userType())) throw BusinessException.forbidden("仅任课教师可发起成绩变更申请");
        long teacherId = requireTeacherId(u);
        Map<String, Object> sc = custom.lockScoreForChange(scoreId);
        if (sc == null) throw BusinessException.notFound("成绩不存在");
        if (((Number) sc.get("teacherId")).longValue() != teacherId) throw BusinessException.forbidden("只能对本人教学班成绩发起变更申请");
        if (!"APPROVED".equals(String.valueOf(sc.get("status")))) throw BusinessException.conflict("仅已审核通过的成绩可以发起变更申请");
        if (mapper.count(QuerySpec.of("*", "score_change_request").and("score_id = ?", scoreId).and("status = 'PENDING'")) > 0)
            throw BusinessException.conflict("该成绩已有待审批的变更申请");

        String mark = req.newMark().trim();
        BigDecimal newTotal;
        try {
            newTotal = GradeCalculator.compute(req.newUsualScore(), req.newMidtermScore(), req.newFinalScore(),
                    dec(sc.get("usualRatio")), dec(sc.get("midtermRatio")), dec(sc.get("finalRatio")), mark);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(e.getMessage());
        }
        if (sameScore(dec(sc.get("usualScore")), req.newUsualScore()) && sameScore(dec(sc.get("midtermScore")), req.newMidtermScore())
                && sameScore(dec(sc.get("finalScore")), req.newFinalScore()) && mark.equals(String.valueOf(sc.get("mark")))) {
            throw new BusinessException("新成绩与原成绩完全相同，无需申请变更");
        }

        StoredAttachment file = storeAttachment(attachment);
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("score_id", scoreId); v.put("teaching_class_id", sc.get("teachingClassId")); v.put("student_id", sc.get("studentId"));
        v.put("applicant_id", u.id()); v.put("applicant_name", u.realName());
        v.put("old_usual_score", sc.get("usualScore")); v.put("old_midterm_score", sc.get("midtermScore")); v.put("old_final_score", sc.get("finalScore"));
        v.put("old_total_score", sc.get("totalScore")); v.put("old_mark", sc.get("mark"));
        v.put("new_usual_score", req.newUsualScore()); v.put("new_midterm_score", req.newMidtermScore()); v.put("new_final_score", req.newFinalScore());
        v.put("new_total_score", newTotal); v.put("new_mark", mark); v.put("reason", req.reason().trim());
        v.put("attachment_name", file == null ? null : file.originalName()); v.put("attachment_path", file == null ? null : file.relativePath());
        v.put("status", "PENDING");
        try {
            mapper.insert("score_change_request", v);
            long id = mapper.lastInsertId();
            audit(sc.get("id") == null ? null : ((Number) sc.get("id")).longValue(), ((Number) sc.get("teachingClassId")).longValue(), ((Number) sc.get("studentId")).longValue(),
                    "CHANGE_APPLY", summary(sc.get("usualScore"), sc.get("midtermScore"), sc.get("finalScore"), sc.get("totalScore"), sc.get("mark")),
                    summary(req.newUsualScore(), req.newMidtermScore(), req.newFinalScore(), newTotal, mark), req.reason().trim(), u);
            Map<String, Object> out = new LinkedHashMap<>(); out.put("id", id); out.put("status", "PENDING"); return out;
        } catch (RuntimeException e) {
            if (file != null) deleteQuietly(file.absolutePath());
            throw e;
        }
    }

    @Transactional
    public void approve(LoginUser u, long id, String comment) {
        requireAdminReviewer(u);
        Map<String, Object> cr = lockPending(u, id);
        Map<String, Object> sc = custom.lockScoreForChange(((Number) cr.get("scoreId")).longValue());
        if (sc == null || !"APPROVED".equals(String.valueOf(sc.get("status")))) throw BusinessException.conflict("成绩状态已变化，申请失效");
        if (!sameScore(dec(cr.get("oldUsualScore")), dec(sc.get("usualScore"))) || !sameScore(dec(cr.get("oldMidtermScore")), dec(sc.get("midtermScore")))
                || !sameScore(dec(cr.get("oldFinalScore")), dec(sc.get("finalScore"))) || !sameScore(dec(cr.get("oldTotalScore")), dec(sc.get("totalScore")))
                || !String.valueOf(cr.get("oldMark")).equals(String.valueOf(sc.get("mark")))) {
            throw BusinessException.conflict("原成绩在申请后已发生变化，请驳回后重新申请");
        }
        int version = ((Number) sc.get("version")).intValue();
        int changed = custom.applyScoreChange(((Number) cr.get("scoreId")).longValue(), dec(cr.get("newUsualScore")), dec(cr.get("newMidtermScore")),
                dec(cr.get("newFinalScore")), dec(cr.get("newTotalScore")), String.valueOf(cr.get("newMark")), version, u.id());
        if (changed != 1) throw BusinessException.conflict("成绩版本冲突，请刷新后重试");
        Map<String, Object> upd = new LinkedHashMap<>();
        upd.put("status", "APPROVED"); upd.put("review_comment", blankToNull(comment)); upd.put("reviewer_id", u.id()); upd.put("reviewer_name", u.realName()); upd.put("reviewed_at", LocalDateTime.now());
        mapper.updateById("score_change_request", id, upd);
        audit(((Number) cr.get("scoreId")).longValue(), ((Number) cr.get("teachingClassId")).longValue(), ((Number) cr.get("studentId")).longValue(),
                "CHANGE_APPROVE", oldSummary(cr), newSummary(cr), blankToBlank(comment, "审批通过"), u);
    }

    @Transactional
    public void reject(LoginUser u, long id, String reason) {
        requireAdminReviewer(u);
        lockPending(u, id);
        Map<String, Object> upd = new LinkedHashMap<>();
        upd.put("status", "REJECTED"); upd.put("review_comment", reason.trim()); upd.put("reviewer_id", u.id()); upd.put("reviewer_name", u.realName()); upd.put("reviewed_at", LocalDateTime.now());
        mapper.updateById("score_change_request", id, upd);
        Map<String, Object> detail = mapper.selectList(QuerySpec.of(SELECT, FROM).and("cr.id = ?", id).unpaged(1)).get(0);
        audit(((Number) detail.get("scoreId")).longValue(), ((Number) detail.get("teachingClassId")).longValue(), ((Number) detail.get("studentId")).longValue(),
                "CHANGE_REJECT", oldSummary(detail), newSummary(detail), reason.trim(), u);
    }

    public Map<String, Object> attachment(LoginUser u, long id) {
        Map<String, Object> cr = mapper.selectList(QuerySpec.of(SELECT + ",cr.attachment_path AS attachmentPath", FROM).and("cr.id = ?", id).unpaged(1)).stream().findFirst()
                .orElseThrow(() -> BusinessException.notFound("成绩变更申请不存在"));
        assertVisible(u, cr);
        String rel = (String) cr.get("attachmentPath");
        if (rel == null || rel.isBlank()) throw BusinessException.notFound("该申请未上传附件");
        Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path file = base.resolve(rel).normalize();
        if (!file.startsWith(base) || !Files.isRegularFile(file)) throw BusinessException.notFound("附件文件不存在或已清理");
        Map<String, Object> out = new LinkedHashMap<>(); out.put("path", file); out.put("name", cr.get("attachmentName")); return out;
    }

    private Map<String, Object> lockPending(LoginUser u, long id) {
        Map<String, Object> cr = custom.lockChangeRequest(id);
        if (cr == null) throw BusinessException.notFound("成绩变更申请不存在");
        if (!"PENDING".equals(String.valueOf(cr.get("status")))) throw BusinessException.conflict("该申请已处理，不能重复审批");
        return cr;
    }
    private void assertVisible(LoginUser u, Map<String, Object> cr) {
        if ("ADMIN".equals(u.userType())) return;
        if ("TEACHER".equals(u.userType())) {
            long tid = requireTeacherId(u);
            if (((Number) cr.get("applicantId")).longValue() != u.id() && ((Number) cr.get("teacherId")).longValue() != tid) throw BusinessException.forbidden("无权查看该变更申请");
            return;
        }
        if ("STUDENT".equals(u.userType())) {
            if (((Number) cr.get("studentId")).longValue() != requireStudentId(u)) throw BusinessException.forbidden("只能查看本人的成绩变更申请");
            return;
        }
        throw BusinessException.forbidden("无权查看该变更申请");
    }
    private void requireAdminReviewer(LoginUser u) {
        if (!"ADMIN".equals(u.userType()) || !u.has("score:change:review")) throw BusinessException.forbidden("仅教务管理员可审批成绩变更");
    }
    private long requireTeacherId(LoginUser u) { Long id = custom.findTeacherIdByUser(u.id()); if (id == null) throw BusinessException.forbidden("教师档案未绑定"); return id; }
    private long requireStudentId(LoginUser u) { Long id = custom.findStudentIdByUser(u.id()); if (id == null) throw BusinessException.forbidden("学生档案未绑定"); return id; }

    private StoredAttachment storeAttachment(MultipartFile file) {
        if (file == null || file.isEmpty()) return null;
        if (file.getSize() > MAX_FILE) throw new BusinessException("附件不能超过 5MB");
        String original = file.getOriginalFilename() == null ? "附件" : Paths.get(file.getOriginalFilename()).getFileName().toString();
        if (original.length() > 120) original = original.substring(original.length() - 120);
        String ext;
        byte[] head;
        try (InputStream in = file.getInputStream()) { head = in.readNBytes(8); } catch (IOException e) { throw new BusinessException("附件读取失败"); }
        if (head.length >= 5 && head[0] == '%' && head[1] == 'P' && head[2] == 'D' && head[3] == 'F' && head[4] == '-') ext = ".pdf";
        else if (head.length >= 8 && (head[0] & 0xff) == 0x89 && head[1] == 'P' && head[2] == 'N' && head[3] == 'G') ext = ".png";
        else if (head.length >= 3 && (head[0] & 0xff) == 0xff && (head[1] & 0xff) == 0xd8 && (head[2] & 0xff) == 0xff) ext = ".jpg";
        else throw new BusinessException("附件仅支持 PDF、PNG、JPG 文件，且文件内容须与格式一致");
        try {
            Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
            Path dir = base.resolve("changes").normalize();
            if (!dir.startsWith(base)) throw new BusinessException("上传目录配置不合法");
            Files.createDirectories(dir);
            String random = UUID.randomUUID().toString().replace("-", "");
            Path target = dir.resolve(random + ext).normalize();
            if (!target.startsWith(dir)) throw new BusinessException("附件路径不合法");
            try (InputStream in = file.getInputStream()) { Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING); }
            return new StoredAttachment(original, "changes/" + random + ext, target);
        } catch (IOException e) {
            throw new BusinessException("附件保存失败，请稍后重试");
        }
    }
    private void deleteQuietly(Path p) { try { Files.deleteIfExists(p); } catch (IOException ignored) { } }
    private void audit(Long scoreId, Long tcId, Long studentId, String action, String before, String after, String reason, LoginUser u) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("score_id", scoreId); v.put("teaching_class_id", tcId); v.put("student_id", studentId); v.put("action", action);
        v.put("before_value", before); v.put("after_value", after); v.put("reason", reason); v.put("operator_id", u.id()); v.put("operator_name", u.realName());
        mapper.insert("score_audit_log", v);
    }
    private String summary(Object u, Object m, Object f, Object t, Object mark) { return "平时=" + plain(u) + ",期中=" + plain(m) + ",期末=" + plain(f) + ",总评=" + plain(t) + ",标记=" + mark; }
    private String oldSummary(Map<String, Object> r) { return summary(r.get("oldUsualScore"), r.get("oldMidtermScore"), r.get("oldFinalScore"), r.get("oldTotalScore"), r.get("oldMark")); }
    private String newSummary(Map<String, Object> r) { return summary(r.get("newUsualScore"), r.get("newMidtermScore"), r.get("newFinalScore"), r.get("newTotalScore"), r.get("newMark")); }
    private String plain(Object v) { return v == null ? "空" : new BigDecimal(String.valueOf(v)).stripTrailingZeros().toPlainString(); }
    private boolean sameScore(BigDecimal a, BigDecimal b) { if (a == null || b == null) return a == b; return a.compareTo(b) == 0; }
    private BigDecimal dec(Object v) { return v == null ? null : v instanceof BigDecimal b ? b : new BigDecimal(String.valueOf(v)); }
    private String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
    private String blankToBlank(String s, String fallback) { return s == null || s.isBlank() ? fallback : s.trim(); }
    private record StoredAttachment(String originalName, String relativePath, Path absolutePath) { }
}

