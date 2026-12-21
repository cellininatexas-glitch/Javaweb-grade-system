package com.gradesystem.grade.controller;

import com.gradesystem.grade.common.ApiResponse;
import com.gradesystem.grade.security.CurrentUser;
import com.gradesystem.grade.security.LoginUser;
import com.gradesystem.grade.service.ExcelExportService;
import com.gradesystem.grade.service.StatisticsService;
import com.gradesystem.grade.service.SystemService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import org.springframework.security.access.prepost.PreAuthorize;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/statistics")
@RequiredArgsConstructor
public class StatisticsController {
    private final StatisticsService service;
    private final ExcelExportService excel;

    @PreAuthorize("hasAuthority('statistics:view')")
    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview() {
        LoginUser u = CurrentUser.get(); SystemService.require(u, "statistics:view"); return ApiResponse.ok(service.overview(u));
    }
    @PreAuthorize("hasAuthority('statistics:view')")
    @GetMapping("/analysis")
    public ApiResponse<Map<String, Object>> analysis(@RequestParam(required = false) Long semesterId, @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) Long teacherId, @RequestParam(required = false) Long classId, @RequestParam(required = false) Long teachingClassId) {
        LoginUser u = CurrentUser.get(); SystemService.require(u, "statistics:view");
        return ApiResponse.ok(service.analysis(u, semesterId, courseId, teacherId, classId, teachingClassId));
    }
    @PreAuthorize("hasAuthority('statistics:view')")
    @GetMapping("/ranking")
    public ApiResponse<List<Map<String, Object>>> ranking(@RequestParam(required = false) Long semesterId, @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) Long teacherId, @RequestParam(required = false) Long classId, @RequestParam(required = false) Long teachingClassId) {
        LoginUser u = CurrentUser.get(); SystemService.require(u, "statistics:view");
        return ApiResponse.ok(service.ranking(u, semesterId, courseId, teacherId, classId, teachingClassId));
    }
    @PreAuthorize("hasAuthority('statistics:view')")
    @GetMapping("/trend")
    public ApiResponse<List<Map<String, Object>>> trend(@RequestParam(required = false) Long semesterId, @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) Long teacherId, @RequestParam(required = false) Long classId, @RequestParam(required = false) Long teachingClassId) {
        LoginUser u = CurrentUser.get(); SystemService.require(u, "statistics:view");
        return ApiResponse.ok(service.trend(u, semesterId, courseId, teacherId, classId, teachingClassId));
    }
    @PreAuthorize("hasAuthority('statistics:export')")
    @GetMapping("/export")
    public void export(@RequestParam(required = false) Long semesterId, @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) Long teacherId, @RequestParam(required = false) Long classId, @RequestParam(required = false) Long teachingClassId,
            HttpServletResponse res) throws IOException {
        LoginUser u = CurrentUser.get(); SystemService.require(u, "statistics:export");
        List<Map<String, Object>> rows = service.ranking(u, semesterId, courseId, teacherId, classId, teachingClassId);
        String filename = "统计报表_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".xlsx";
        res.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        res.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20"));
        excel.exportStatistics(res.getOutputStream(), rows);
    }
}
