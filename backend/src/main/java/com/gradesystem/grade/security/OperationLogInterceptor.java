package com.gradesystem.grade.security;

import com.gradesystem.grade.mapper.DynamicSqlMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** 统一记录写操作与导出操作；只记录路由和结果摘要，不采集请求体，避免密码、令牌等敏感信息落表。 */
@Component
@RequiredArgsConstructor
public class OperationLogInterceptor implements HandlerInterceptor {
    public static final String ACTION_ATTR = "oplog.action";
    public static final String DETAIL_ATTR = "oplog.detail";
    private static final String START = "oplog.start";
    private final DynamicSqlMapper mapper;
    private static final Pattern TC_ROSTER = Pattern.compile("^/api/v1/teaching-classes/\\d+/roster$");
    private static final Pattern TC_PUBLISH = Pattern.compile("^/api/v1/teaching-classes/\\d+/publish$");
    private static final Pattern SCORE_SUBMIT = Pattern.compile("^/api/v1/scores/entry/\\d+/submit$");
    private static final Pattern SCORE_ENTRY = Pattern.compile("^/api/v1/scores/entry/\\d+$");
    private static final Pattern SCORE_REVIEW = Pattern.compile("^/api/v1/scores/review/\\d+/(approve|reject)$");
    private static final Pattern CHANGE_APPLY = Pattern.compile("^/api/v1/scores/\\d+/change-requests$");
    private static final Pattern CHANGE_REVIEW = Pattern.compile("^/api/v1/change-requests/\\d+/(approve|reject)$");
    private static final Pattern USER_STATUS = Pattern.compile("^/api/v1/system/users/\\d+/status$");
    private static final Pattern USER_RESET = Pattern.compile("^/api/v1/system/users/\\d+/reset-password$");
    private static final Pattern ROLE_PERMS = Pattern.compile("^/api/v1/system/roles/\\d+/permissions$");
    private static final Map<String, String> MODULES = Map.ofEntries(
            Map.entry("system", "系统管理"), Map.entry("base", "基础数据"), Map.entry("teaching-classes", "教学班"),
            Map.entry("scores", "成绩管理"), Map.entry("statistics", "统计分析"), Map.entry("change-requests", "成绩变更"),
            Map.entry("logs", "日志管理"), Map.entry("auth", "个人中心"));

    /** 业务服务可补充语义化动作和脱敏摘要，拦截器在请求结束时统一落库。 */
    public static void mark(String action, String detail) {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            sra.getRequest().setAttribute(ACTION_ATTR, action);
            sra.getRequest().setAttribute(DETAIL_ATTR, detail);
        }
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        req.setAttribute(START, System.currentTimeMillis());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse res, Object handler, Exception ex) {
        String method = req.getMethod();
        String path = req.getRequestURI();
        boolean write = List.of("POST", "PUT", "DELETE").contains(method);
        boolean isExport = "GET".equals(method) && path.contains("/export");
        if ((!write && !isExport) || "/api/v1/auth/login".equals(path)) return;
        try {
            Authentication a = SecurityContextHolder.getContext().getAuthentication();
            LoginUser user = a != null && a.getPrincipal() instanceof LoginUser u ? u : null;
            String[] parts = path.split("/");
            String key = parts.length > 3 ? parts[3] : "system";
            String module = MODULES.getOrDefault(key, "系统");
            boolean ok = res.getStatus() < 400 && ex == null;
            String action = req.getAttribute(ACTION_ATTR) instanceof String s && !s.isBlank()
                    ? s : inferAction(method, path, isExport);
            String detail = req.getAttribute(DETAIL_ATTR) instanceof String s && !s.isBlank()
                    ? s : (ok ? "接口操作成功，HTTP " + res.getStatus() : "接口操作失败，HTTP " + res.getStatus() + "（未记录请求体）");
            if (detail.length() > 480) detail = detail.substring(0, 480);

            Map<String, Object> v = new LinkedHashMap<>();
            v.put("user_id", user == null ? null : user.id());
            v.put("username", user == null ? null : user.username());
            v.put("module", module);
            v.put("action", action);
            v.put("method", method);
            v.put("path", path.length() > 200 ? path.substring(0, 200) : path);
            v.put("result", ok ? "SUCCESS" : "FAIL");
            v.put("detail", detail);
            v.put("ip", clientIp(req));
            Object start = req.getAttribute(START);
            v.put("duration_ms", start instanceof Long s ? (int) Math.max(0, System.currentTimeMillis() - s) : 0);
            mapper.insert("sys_operation_log", v);
        } catch (Exception ignored) {
            // 日志失败不得影响主业务，也不向客户端泄露日志内部信息。
        }
    }

    private String inferAction(String method, String path, boolean isExport) {
        if (isExport) return path.contains("/statistics/") ? "导出统计报表" : path.contains("/my/export") ? "导出个人成绩单" : "导出成绩明细";
        if ("/api/v1/auth/logout".equals(path)) return "退出登录";
        if ("/api/v1/auth/password".equals(path)) return "修改密码";
        if ("/api/v1/auth/profile".equals(path)) return "修改个人资料";
        if (TC_PUBLISH.matcher(path).matches()) return "发布教学班";
        if (TC_ROSTER.matcher(path).matches()) return "POST".equals(method) ? "加选学生" : "退选学生";
        if (SCORE_ENTRY.matcher(path).matches()) return "保存成绩草稿";
        if (SCORE_SUBMIT.matcher(path).matches()) return "提交成绩审核";
        var review = SCORE_REVIEW.matcher(path);
        if (review.matches()) return "approve".equals(review.group(1)) ? "审核通过成绩" : "退回成绩";
        if (CHANGE_APPLY.matcher(path).matches()) return "发起成绩变更申请";
        var change = CHANGE_REVIEW.matcher(path);
        if (change.matches()) return "approve".equals(change.group(1)) ? "审批通过成绩变更" : "驳回成绩变更申请";
        if (USER_STATUS.matcher(path).matches()) return "修改账号状态";
        if (USER_RESET.matcher(path).matches()) return "重置用户密码";
        if (ROLE_PERMS.matcher(path).matches()) return "角色权限授权";
        if (path.startsWith("/api/v1/system/users")) return switch (method) { case "POST" -> "新增用户"; case "PUT" -> "修改用户"; default -> "删除用户"; };
        if (path.startsWith("/api/v1/teaching-classes")) return switch (method) { case "POST" -> "新增教学班"; case "PUT" -> "修改教学班"; default -> "删除教学班"; };
        if (path.startsWith("/api/v1/base/")) {
            String action = switch (method) { case "POST" -> "新增"; case "PUT" -> "修改"; default -> "删除"; };
            String resource = path.contains("/colleges") ? "学院" : path.contains("/majors") ? "专业" : path.contains("/classes") ? "行政班"
                    : path.contains("/students") ? "学生" : path.contains("/teachers") ? "教师" : path.contains("/courses") ? "课程" : path.contains("/semesters") ? "学期" : "基础数据";
            return action + resource;
        }
        return switch (method) { case "POST" -> "执行新增操作"; case "PUT" -> "执行修改操作"; default -> "执行删除操作"; };
    }

    private String clientIp(HttpServletRequest r) {
        String x = r.getHeader("X-Forwarded-For");
        String ip = x == null || x.isBlank() ? r.getRemoteAddr() : x.split(",")[0].trim();
        return ip.length() > 64 ? ip.substring(0, 64) : ip;
    }
}
