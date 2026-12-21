package com.gradesystem.grade.mapper;

import org.apache.ibatis.jdbc.SQL;

import java.util.Map;

public class SqlProvider {
    private static String where(QuerySpec q) {
        if (q.conditions.isEmpty()) return "";
        return " WHERE " + String.join(" AND ", q.conditions).replace("<", "&lt;");
    }
    public String selectList(Map<String, Object> p) {
        QuerySpec q = (QuerySpec) p.get("q");
        StringBuilder sb = new StringBuilder("<script>SELECT ").append(q.select).append(" FROM ").append(q.from).append(where(q));
        if (q.orderBy != null && !q.orderBy.isBlank()) sb.append(" ORDER BY ").append(q.orderBy);
        sb.append(" LIMIT #{q.limit} OFFSET #{q.offset}</script>");
        return sb.toString();
    }
    public String count(Map<String, Object> p) {
        QuerySpec q = (QuerySpec) p.get("q");
        return "<script>SELECT COUNT(*) AS total FROM " + q.from + where(q) + "</script>";
    }
    public String insert(Map<String, Object> p) {
        @SuppressWarnings("unchecked") Map<String, Object> values = (Map<String, Object>) p.get("values");
        StringBuilder sb = new StringBuilder("<script>INSERT INTO ").append(p.get("table")).append(" <foreach collection=\"values\" index=\"key\" item=\"value\" open=\"(\" separator=\",\" close=\")\">${key}</foreach> VALUES <foreach collection=\"values\" item=\"value\" open=\"(\" separator=\",\" close=\")\">#{value}</foreach></script>");
        return sb.toString();
    }
    public String updateById(Map<String, Object> p) {
        @SuppressWarnings("unchecked") Map<String, Object> values = (Map<String, Object>) p.get("values");
        if (values == null || values.isEmpty()) throw new IllegalArgumentException("更新字段不能为空");
        return "<script>UPDATE " + p.get("table") + " SET <foreach collection=\"values\" index=\"key\" item=\"value\" separator=\",\">${key}=#{value}</foreach> WHERE id=#{id}</script>";
    }
    public String deleteById(Map<String, Object> p) {
        return "DELETE FROM " + p.get("table") + " WHERE id=#{id}";
    }
}