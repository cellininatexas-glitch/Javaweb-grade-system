package com.gradesystem.grade.security;

import com.gradesystem.grade.mapper.DynamicSqlMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class OperationLogInterceptor implements HandlerInterceptor {
    private final DynamicSqlMapper mapper;
    private static final String START = "oplog.start";
    private static final Map<String, String> MODULES = Map.ofEntries(Map.entry("system", "系统管理"), Map.entry("base", "基础数据"), Map.entry("teaching-classes", "教学班"), Map.entry("scores", "成绩管理"), Map.entry("statistics", "统计分析"), Map.entry("change-requests", "成绩变更"), Map.entry("logs", "日志管理"), Map.entry("auth", "个人中心"));

    @Override public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) { req.setAttribute(START, System.currentTimeMillis()); return true; }

    @Override public void afterCompletion(HttpServletRequest req, HttpServletResponse res, Object handler, Exception ex) {
        String method = req.getMethod();
        String path = req.getRequestURI();
        boolean write = List.of("POST", "PUT", "DELETE").contains(method);
        boolean isExport = "GET".equals(method) && path.contains("/export");
        if ((!write && !isExport) || "/api/auth/login".equals(path)) return;
        try {
            Authentication a = SecurityContextHolder.getContext().getAuthentication();
            LoginUser user = a != null && a.getPrincipal() instanceof LoginUser u ? u : null;
            String[] parts = path.split("/");
            String key = parts.length > 2 ? parts[2] : "system";
            String module = MODULES.getOrDefault(key, "系统");
            boolean ok = res.getStatus() < 400 && ex == null;
            Map<String, Object> v = new LinkedHashMap<>();
            v.put("user_id", user == null ? null : user.id()); v.put("username", user == null ? null : user.username());
            v.put("module", module); v.put("action", isExport ? "导出" : switch (method) { case "POST" -> "新增/执行"; case "PUT" -> "修改"; default -> "删除"; });
            v.put("method", method); v.put("path", path); v.put("result", ok ? "SUCCESS" : "FAIL");
            v.put("detail", ok ? "接口操作成功" : "接口操作失败，状态码 " + res.getStatus()); v.put("ip", clientIp(req));
            v.put("duration_ms", (int) (System.currentTimeMillis() - ((Long) req.getAttribute(START))));
            mapper.insert("sys_operation_log", v);
        } catch (Exception ignored) { /* 日志失败不影响主业务 */ }
    }
    private String clientIp(HttpServletRequest r) { String x = r.getHeader("X-Forwarded-For"); return x == null || x.isBlank() ? r.getRemoteAddr() : x.split(",")[0].trim(); }
}