package com.gradesystem.grade.controller;

import com.gradesystem.grade.common.ApiResponse;
import com.gradesystem.grade.common.PageResult;
import com.gradesystem.grade.mapper.DynamicSqlMapper;
import com.gradesystem.grade.mapper.QuerySpec;
import com.gradesystem.grade.security.CurrentUser;
import com.gradesystem.grade.service.SystemService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import org.springframework.security.access.prepost.PreAuthorize;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/logs")
@RequiredArgsConstructor
public class LogController {
    private final DynamicSqlMapper mapper;

    @PreAuthorize("hasAuthority('log:operation:list')")
    @GetMapping("/operation")
    public ApiResponse<PageResult<Map<String, Object>>> operation(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword, @RequestParam(required = false) String module, @RequestParam(required = false) String result,
            @RequestParam(required = false) LocalDate startDate, @RequestParam(required = false) LocalDate endDate) {
        SystemService.require(CurrentUser.get(), "log:operation:list");
        int p = Math.max(1, page), s = Math.min(100, Math.max(1, size));
        QuerySpec q = QuerySpec.of("id,user_id AS userId,username,module,action,method,path,result,detail,ip,duration_ms AS durationMs,created_at AS createdAt", "sys_operation_log");
        if (keyword != null && !keyword.isBlank()) { String k = "%" + keyword.trim() + "%"; q.and("(username LIKE ? OR module LIKE ? OR action LIKE ? OR path LIKE ? OR ip LIKE ?)", k, k, k, k, k); }
        if (module != null && !module.isBlank()) q.and("module = ?", module.trim());
        if (result != null && !result.isBlank()) q.and("result = ?", result.trim());
        if (startDate != null) q.and("created_at >= ?", startDate.atStartOfDay());
        if (endDate != null) q.and("created_at <= ?", endDate.atTime(LocalTime.MAX));
        q.order("created_at DESC,id DESC").page(p, s);
        return ApiResponse.ok(PageResult.of(mapper.selectList(q), mapper.count(q), p, s));
    }

    @PreAuthorize("hasAuthority('log:audit:list')")
    @GetMapping("/audit")
    public ApiResponse<PageResult<Map<String, Object>>> audit(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword, @RequestParam(required = false) String action,
            @RequestParam(required = false) LocalDate startDate, @RequestParam(required = false) LocalDate endDate) {
        SystemService.require(CurrentUser.get(), "log:audit:list");
        int p = Math.max(1, page), s = Math.min(100, Math.max(1, size));
        QuerySpec q = QuerySpec.of("a.id,a.score_id AS scoreId,a.teaching_class_id AS teachingClassId,tc.code AS teachingClassCode,a.student_id AS studentId,st.student_no AS studentNo,st.name AS studentName,a.action,a.before_value AS beforeValue,a.after_value AS afterValue,a.reason,a.operator_id AS operatorId,a.operator_name AS operatorName,a.created_at AS createdAt",
                "score_audit_log a LEFT JOIN teaching_class tc ON tc.id=a.teaching_class_id LEFT JOIN student st ON st.id=a.student_id");
        if (keyword != null && !keyword.isBlank()) { String k = "%" + keyword.trim() + "%"; q.and("(st.student_no LIKE ? OR st.name LIKE ? OR tc.code LIKE ? OR a.operator_name LIKE ? OR a.reason LIKE ?)", k, k, k, k, k); }
        if (action != null && !action.isBlank()) q.and("a.action = ?", action.trim());
        if (startDate != null) q.and("a.created_at >= ?", startDate.atStartOfDay());
        if (endDate != null) q.and("a.created_at <= ?", endDate.atTime(LocalTime.MAX));
        q.order("a.created_at DESC,a.id DESC").page(p, s);
        return ApiResponse.ok(PageResult.of(mapper.selectList(q), mapper.count(q), p, s));
    }
}
