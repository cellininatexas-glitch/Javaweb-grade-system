package com.gradesystem.grade.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

/** 对白名单表提供参数化 CRUD 与分页；复杂联表查询见各专用 Mapper。 */
@Mapper
public interface DynamicSqlMapper {
    @SelectProvider(type = SqlProvider.class, method = "selectList")
    List<Map<String, Object>> selectList(@Param("q") QuerySpec q);

    @SelectProvider(type = SqlProvider.class, method = "count")
    long count(@Param("q") QuerySpec q);

    default Map<String, Object> findById(String table, long id) {
        return selectList(QuerySpec.of("*", table).and("id = ?", id)).stream().findFirst().orElse(null);
    }

    @InsertProvider(type = SqlProvider.class, method = "insert")
    int insert(@Param("table") String table, @Param("values") Map<String, Object> values);

    @Select("SELECT LAST_INSERT_ID()")
    long lastInsertId();

    @UpdateProvider(type = SqlProvider.class, method = "updateById")
    int updateById(@Param("table") String table, @Param("id") long id, @Param("values") Map<String, Object> values);

    @DeleteProvider(type = SqlProvider.class, method = "deleteById")
    int deleteById(@Param("table") String table, @Param("id") long id);
}