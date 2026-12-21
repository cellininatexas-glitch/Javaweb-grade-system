package com.gradesystem.grade.mapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 内部查询规格。表名、字段、排序均由 Service 白名单静态给出；用户输入只进入参数绑定。 */
public class QuerySpec {
    public String select = "*";
    public String from;
    public String orderBy;
    public int page = 1;
    public int size = 10;
    public int offset = 0;
    public int limit = 10;
    public final List<String> conditions = new ArrayList<>();
    public final Map<String, Object> params = new LinkedHashMap<>();

    public static QuerySpec of(String select, String from) {
        QuerySpec q = new QuerySpec(); q.select = select; q.from = from; return q;
    }
    public QuerySpec and(String condition, Object... values) {
        String c = condition;
        for (Object value : values) {
            int idx = c.indexOf('?');
            if (idx < 0) throw new IllegalArgumentException("条件占位符数量不匹配");
            String name = "p" + params.size();
            params.put(name, value);
            c = c.substring(0, idx) + "#{q.params." + name + "}" + c.substring(idx + 1);
        }
        if (c.indexOf('?') >= 0) throw new IllegalArgumentException("条件占位符数量不匹配");
        conditions.add(c);
        return this;
    }
    public QuerySpec order(String value) { this.orderBy = value; return this; }
    public QuerySpec unpaged(int max) { this.page = 1; this.size = max; this.offset = 0; this.limit = max; return this; }
    public QuerySpec page(int page, int size) {
        this.page = Math.max(1, page); this.size = Math.min(100, Math.max(1, size));
        this.offset = (this.page - 1) * this.size; this.limit = this.size; return this;
    }
}