-- =====================================================================
-- 大学成绩管理系统 · 数据库完整性与业务口径只读校验脚本
-- 文件：sql/03_validate.sql
-- 说明：全部语句均为 SELECT（只读，不修改任何数据）。建议在演示库 grade_system
--       导入 01_schema.sql 与 02_seed.sql 之后执行：
--         mysql --default-character-set=utf8mb4 -t grade_system < sql/03_validate.sql
-- 输出：每个检查项一行，result 列 PASS/FAIL；最后一行 SUMMARY 汇总。
-- =====================================================================
SET NAMES utf8mb4;

WITH stats AS (
    SELECT
        (SELECT COUNT(*) FROM college)                                   AS college_cnt,
        (SELECT COUNT(*) FROM major)                                     AS major_cnt,
        (SELECT COUNT(*) FROM class_info)                                AS class_cnt,
        (SELECT COUNT(*) FROM teacher)                                   AS teacher_cnt,
        (SELECT COUNT(*) FROM student)                                   AS student_cnt,
        (SELECT COUNT(*) FROM course)                                    AS course_cnt,
        (SELECT COUNT(*) FROM semester)                                  AS semester_cnt,
        (SELECT COUNT(*) FROM semester WHERE is_current = 1)             AS current_semester_cnt,
        (SELECT COUNT(*) FROM teaching_class)                            AS tc_cnt,
        (SELECT COUNT(*) FROM teaching_class_clazz)                      AS tcc_cnt,
        (SELECT COUNT(*) FROM teaching_class_student)                    AS tcs_cnt,
        (SELECT COUNT(*) FROM score)                                     AS score_cnt,
        (SELECT COUNT(*) FROM score_change_request)                      AS change_cnt,
        (SELECT COUNT(*) FROM score_audit_log)                           AS audit_cnt,
        (SELECT COUNT(*) FROM sys_operation_log)                         AS oplog_cnt,
        (SELECT COUNT(*) FROM sys_role)                                  AS role_cnt,
        (SELECT COUNT(*) FROM sys_role_permission rp JOIN sys_role r ON r.id = rp.role_id WHERE r.code = 'ADMIN')   AS perm_admin,
        (SELECT COUNT(*) FROM sys_role_permission rp JOIN sys_role r ON r.id = rp.role_id WHERE r.code = 'TEACHER') AS perm_teacher,
        (SELECT COUNT(*) FROM sys_role_permission rp JOIN sys_role r ON r.id = rp.role_id WHERE r.code = 'STUDENT') AS perm_student,
        (SELECT COUNT(DISTINCT status) FROM score)                       AS score_status_kinds,
        (SELECT COUNT(DISTINCT mark) FROM score WHERE status <> 'DRAFT') AS mark_kinds_non_draft,
        (SELECT COUNT(DISTINCT status) FROM score_change_request)        AS change_status_kinds,
        -- 唯一性重复计数（重复组数）
        (SELECT COUNT(*) FROM (SELECT username FROM sys_user GROUP BY username HAVING COUNT(*) > 1) d)              AS dup_username,
        (SELECT COUNT(*) FROM (SELECT student_no FROM student GROUP BY student_no HAVING COUNT(*) > 1) d)          AS dup_student_no,
        (SELECT COUNT(*) FROM (SELECT teacher_no FROM teacher GROUP BY teacher_no HAVING COUNT(*) > 1) d)          AS dup_teacher_no,
        (SELECT COUNT(*) FROM (SELECT code FROM course GROUP BY code HAVING COUNT(*) > 1) d)                       AS dup_course_code,
        (SELECT COUNT(*) FROM (SELECT code FROM teaching_class GROUP BY code HAVING COUNT(*) > 1) d)               AS dup_tc_code,
        (SELECT COUNT(*) FROM (SELECT teaching_class_id, student_id FROM teaching_class_student
                               GROUP BY teaching_class_id, student_id HAVING COUNT(*) > 1) d)                     AS dup_roster,
        (SELECT COUNT(*) FROM (SELECT teaching_class_id, student_id FROM score
                               GROUP BY teaching_class_id, student_id HAVING COUNT(*) > 1) d)                     AS dup_score,
        (SELECT COUNT(*) FROM (SELECT score_id FROM score_change_request WHERE status = 'PENDING'
                               GROUP BY score_id HAVING COUNT(*) > 1) d)                                           AS dup_pending_change,
        -- 关联完整性异常计数
        (SELECT COUNT(*) FROM score s
          WHERE NOT EXISTS (SELECT 1 FROM teaching_class_student t
                             WHERE t.teaching_class_id = s.teaching_class_id AND t.student_id = s.student_id))   AS score_not_in_roster,
        (SELECT COUNT(*) FROM score s
          JOIN teaching_class_student t ON t.teaching_class_id = s.teaching_class_id AND t.student_id = s.student_id
          JOIN student st ON st.id = s.student_id
          WHERE t.source = 'NORMAL'
            AND NOT EXISTS (SELECT 1 FROM teaching_class_clazz c
                             WHERE c.teaching_class_id = s.teaching_class_id AND c.class_id = st.class_id))      AS wrong_admin_class,
        (SELECT COUNT(*) FROM teaching_class tc
          WHERE NOT EXISTS (SELECT 1 FROM teaching_class_student t WHERE t.teaching_class_id = tc.id))             AS tc_without_roster,
        (SELECT COUNT(*) FROM teacher t WHERE NOT EXISTS (SELECT 1 FROM sys_user u WHERE u.id = t.user_id))        AS orphan_teacher_user,
        (SELECT COUNT(*) FROM student s WHERE NOT EXISTS (SELECT 1 FROM sys_user u WHERE u.id = s.user_id))        AS orphan_student_user,
        -- 规则一致性异常计数
        (SELECT COUNT(*) FROM teaching_class
          WHERE usual_ratio + midterm_ratio + final_ratio <> 100)                                                  AS bad_ratio_sum,
        (SELECT COUNT(*) FROM teaching_class tc
          WHERE (SELECT COUNT(*) FROM teaching_class_student t WHERE t.teaching_class_id = tc.id) > tc.capacity)   AS over_capacity,
        (SELECT COUNT(*) FROM score
          WHERE (usual_score IS NOT NULL AND (usual_score < 0 OR usual_score > 100))
             OR (midterm_score IS NOT NULL AND (midterm_score < 0 OR midterm_score > 100))
             OR (final_score IS NOT NULL AND (final_score < 0 OR final_score > 100))
             OR (total_score IS NOT NULL AND (total_score < 0 OR total_score > 100)))                              AS score_out_of_range,
        (SELECT COUNT(*) FROM score
          WHERE status NOT IN ('DRAFT','SUBMITTED','APPROVED','REJECTED'))                                         AS bad_score_status,
        (SELECT COUNT(*) FROM score
          WHERE mark NOT IN ('NORMAL','ABSENT','DEFERRED','CHEAT'))                                                AS bad_score_mark,
        (SELECT COUNT(*) FROM score
          WHERE (mark IN ('ABSENT','CHEAT') AND (total_score IS NULL OR total_score <> 0.00))
             OR (mark = 'DEFERRED' AND total_score IS NOT NULL))                                                   AS bad_mark_total,
        (SELECT COUNT(*) FROM score s JOIN teaching_class tc ON tc.id = s.teaching_class_id
          WHERE s.mark = 'NORMAL' AND s.total_score IS NOT NULL
            AND (s.usual_score IS NULL OR s.final_score IS NULL
                 OR (tc.midterm_ratio > 0 AND s.midterm_score IS NULL)
                 OR s.total_score <> ROUND((s.usual_score * tc.usual_ratio
                     + COALESCE(s.midterm_score, 0) * tc.midterm_ratio
                     + s.final_score * tc.final_ratio) / 100, 2)))                                                    AS bad_total_formula,
        (SELECT COUNT(*) FROM score
          WHERE status IN ('SUBMITTED','APPROVED') AND mark <> 'DEFERRED' AND total_score IS NULL)                  AS missing_total,
        (SELECT COUNT(*) FROM score_change_request cr
          WHERE cr.status = 'APPROVED'
            AND NOT EXISTS (SELECT 1 FROM score_audit_log a
                             WHERE a.score_id = cr.score_id AND a.action = 'CHANGE_APPROVE'))                          AS missing_change_audit
),
gpa AS (
    SELECT COUNT(*) AS course_cnt,
           COALESCE(SUM(c.credit), 0) AS credits,
           COALESCE(ROUND(SUM(s.total_score * c.credit) / NULLIF(SUM(c.credit), 0), 2), 0) AS weighted_avg,
           COALESCE(ROUND(SUM((CASE
               WHEN s.total_score >= 90 THEN 4.0 WHEN s.total_score >= 85 THEN 3.7
               WHEN s.total_score >= 82 THEN 3.3 WHEN s.total_score >= 78 THEN 3.0
               WHEN s.total_score >= 75 THEN 2.7 WHEN s.total_score >= 72 THEN 2.3
               WHEN s.total_score >= 68 THEN 2.0 WHEN s.total_score >= 64 THEN 1.5
               WHEN s.total_score >= 60 THEN 1.0 ELSE 0.0 END) * c.credit)
               / NULLIF(SUM(c.credit), 0), 2), 0) AS gpa
    FROM score s
    JOIN teaching_class tc ON tc.id = s.teaching_class_id
    JOIN course c ON c.id = tc.course_id
    WHERE s.student_id = 1 AND s.status = 'APPROVED' AND s.mark <> 'DEFERRED' AND s.total_score IS NOT NULL
),
checks AS (
    SELECT 'C01' AS check_id, '学院数量达标' AS check_name, '>= 3' AS expected, CAST(college_cnt AS CHAR) AS actual, IF(college_cnt >= 3, 'PASS', 'FAIL') AS result FROM stats
    UNION ALL SELECT 'C02', '专业数量达标', '>= 6', CAST(major_cnt AS CHAR), IF(major_cnt >= 6, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C03', '行政班数量达标', '>= 8', CAST(class_cnt AS CHAR), IF(class_cnt >= 8, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C04', '教师数量达标', '>= 18', CAST(teacher_cnt AS CHAR), IF(teacher_cnt >= 18, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C05', '学生数量达标', '>= 240', CAST(student_cnt AS CHAR), IF(student_cnt >= 240, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C06', '课程数量达标', '>= 20', CAST(course_cnt AS CHAR), IF(course_cnt >= 20, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C07', '学期数量达标', '>= 3', CAST(semester_cnt AS CHAR), IF(semester_cnt >= 3, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C08', '当前学期唯一', '= 1', CAST(current_semester_cnt AS CHAR), IF(current_semester_cnt = 1, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C09', '教学班数量达标', '>= 40', CAST(tc_cnt AS CHAR), IF(tc_cnt >= 40, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C10', '教学班-行政班关联存在', '>= 40', CAST(tcc_cnt AS CHAR), IF(tcc_cnt >= 40, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C11', '教学班名单记录达标', '>= 1200', CAST(tcs_cnt AS CHAR), IF(tcs_cnt >= 1200, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C12', '成绩记录达标', '>= 1200', CAST(score_cnt AS CHAR), IF(score_cnt >= 1200, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C13', '成绩变更申请达标', '>= 5', CAST(change_cnt AS CHAR), IF(change_cnt >= 5, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C14', '成绩审计日志达标', '>= 20', CAST(audit_cnt AS CHAR), IF(audit_cnt >= 20, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C15', '系统操作日志达标', '>= 20', CAST(oplog_cnt AS CHAR), IF(oplog_cnt >= 20, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C16', '角色数量正确', '= 3', CAST(role_cnt AS CHAR), IF(role_cnt = 3, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C17', '管理员角色权限数正确', '= 37', CAST(perm_admin AS CHAR), IF(perm_admin = 37, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C18', '教师角色权限数正确', '= 12', CAST(perm_teacher AS CHAR), IF(perm_teacher = 12, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C19', '学生角色权限数正确', '= 6', CAST(perm_student AS CHAR), IF(perm_student = 6, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C20', '成绩状态类型齐全', '= 4', CAST(score_status_kinds AS CHAR), IF(score_status_kinds = 4, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C21', '非草稿成绩标记类型齐全', '= 4', CAST(mark_kinds_non_draft AS CHAR), IF(mark_kinds_non_draft = 4, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C22', '变更申请状态类型齐全', '= 3', CAST(change_status_kinds AS CHAR), IF(change_status_kinds = 3, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C23', '用户名无重复', '= 0', CAST(dup_username AS CHAR), IF(dup_username = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C24', '学号无重复', '= 0', CAST(dup_student_no AS CHAR), IF(dup_student_no = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C25', '工号无重复', '= 0', CAST(dup_teacher_no AS CHAR), IF(dup_teacher_no = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C26', '课程代码无重复', '= 0', CAST(dup_course_code AS CHAR), IF(dup_course_code = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C27', '教学班代码无重复', '= 0', CAST(dup_tc_code AS CHAR), IF(dup_tc_code = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C28', '教学班名单无重复', '= 0', CAST(dup_roster AS CHAR), IF(dup_roster = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C29', '成绩(教学班+学生)无重复', '= 0', CAST(dup_score AS CHAR), IF(dup_score = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C30', '同一成绩仅一个待审变更申请', '= 0', CAST(dup_pending_change AS CHAR), IF(dup_pending_change = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C31', '成绩学生均在教学班名单内', '= 0', CAST(score_not_in_roster AS CHAR), IF(score_not_in_roster = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C32', '正常名单学生属于关联行政班', '= 0', CAST(wrong_admin_class AS CHAR), IF(wrong_admin_class = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C33', '教学班均已生成名单', '= 0', CAST(tc_without_roster AS CHAR), IF(tc_without_roster = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C34', '教师账号关联无孤儿', '= 0', CAST(orphan_teacher_user AS CHAR), IF(orphan_teacher_user = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C35', '学生账号关联无孤儿', '= 0', CAST(orphan_student_user AS CHAR), IF(orphan_student_user = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C36', '教学班成绩比例之和均为 100', '= 0', CAST(bad_ratio_sum AS CHAR), IF(bad_ratio_sum = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C37', '教学班名单人数不超过容量', '= 0', CAST(over_capacity AS CHAR), IF(over_capacity = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C38', '成绩字段均在 0-100 范围内', '= 0', CAST(score_out_of_range AS CHAR), IF(score_out_of_range = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C39', '成绩状态枚举合法', '= 0', CAST(bad_score_status AS CHAR), IF(bad_score_status = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C40', '成绩标记枚举合法', '= 0', CAST(bad_score_mark AS CHAR), IF(bad_score_mark = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C41', '缺考/作弊记 0 分且缓考总评为空', '= 0', CAST(bad_mark_total AS CHAR), IF(bad_mark_total = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C42', '正常成绩总评与比例公式一致', '= 0', CAST(bad_total_formula AS CHAR), IF(bad_total_formula = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C43', '提交/通过的非缓考成绩均有总评', '= 0', CAST(missing_total AS CHAR), IF(missing_total = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C44', '通过的变更申请均有 CHANGE_APPROVE 审计', '= 0', CAST(missing_change_audit AS CHAR), IF(missing_change_audit = 0, 'PASS', 'FAIL') FROM stats
    UNION ALL SELECT 'C45', '学生1已通过课程门数', '= 10', CAST(course_cnt AS CHAR), IF(course_cnt = 10, 'PASS', 'FAIL') FROM gpa
    UNION ALL SELECT 'C46', '学生1已获学分', '= 32.5', CAST(credits AS CHAR), IF(credits = 32.5, 'PASS', 'FAIL') FROM gpa
    UNION ALL SELECT 'C47', '学生1加权平均分', '= 78.57', CAST(weighted_avg AS CHAR), IF(weighted_avg = 78.57, 'PASS', 'FAIL') FROM gpa
    UNION ALL SELECT 'C48', '学生1平均学分绩点 GPA', '= 2.79', CAST(gpa AS CHAR), IF(gpa = 2.79, 'PASS', 'FAIL') FROM gpa
)
SELECT check_id, check_name, expected, actual, result FROM checks
UNION ALL
SELECT 'SUMMARY', CONCAT('共 ', COUNT(*), ' 项检查，通过 ', SUM(result = 'PASS'), ' 项，失败 ', SUM(result = 'FAIL'), ' 项'), 'FAIL = 0', CAST(SUM(result = 'FAIL') AS CHAR), IF(SUM(result = 'FAIL') = 0, 'PASS', 'FAIL') FROM checks;
