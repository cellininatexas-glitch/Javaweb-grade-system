package com.gradesystem.grade.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** 业务专用查询：参数均经 MyBatis #{} 绑定。 */
@Mapper
public interface CustomSqlMapper {
    @Select("SELECT u.id,u.username,u.password,u.real_name AS realName,u.user_type AS userType,u.phone,u.email,u.status,u.last_login_at AS lastLoginAt,r.code AS roleCode FROM sys_user u JOIN sys_user_role ur ON ur.user_id=u.id JOIN sys_role r ON r.id=ur.role_id WHERE u.username=#{username} LIMIT 1")
    Map<String, Object> findLoginUser(String username);

    @Select("SELECT DISTINCT p.code FROM sys_permission p JOIN sys_role_permission rp ON rp.permission_id=p.id JOIN sys_user_role ur ON ur.role_id=rp.role_id WHERE ur.user_id=#{userId} ORDER BY p.code")
    List<String> findPermissions(long userId);

    @Select("SELECT p.id,p.code,p.name,p.type,p.parent_id AS parentId,p.path,p.icon,p.sort_no AS sortNo FROM sys_permission p JOIN sys_role_permission rp ON rp.permission_id=p.id JOIN sys_user_role ur ON ur.role_id=rp.role_id WHERE ur.user_id=#{userId} ORDER BY p.sort_no,p.id")
    List<Map<String, Object>> findMenus(long userId);

    @Select("SELECT DISTINCT s.id,s.student_no AS studentNo,s.name,s.gender,s.class_id AS classId,ci.name AS className,m.name AS majorName,c.name AS collegeName,s.enrollment_year AS enrollmentYear,s.phone,s.email,s.status,s.user_id AS userId FROM student s JOIN class_info ci ON ci.id=s.class_id JOIN major m ON m.id=ci.major_id JOIN college c ON c.id=m.college_id WHERE s.user_id=#{userId}")
    Map<String, Object> findStudentByUser(long userId);

    @Select("SELECT DISTINCT t.id,t.teacher_no AS teacherNo,t.name,t.gender,t.college_id AS collegeId,c.name AS collegeName,t.title,t.phone,t.email,t.status,t.user_id AS userId FROM teacher t JOIN college c ON c.id=t.college_id WHERE t.user_id=#{userId}")
    Map<String, Object> findTeacherByUser(long userId);

    @Select("SELECT tc.id,tc.code,tc.course_id AS courseId,c.code AS courseCode,c.name AS courseName,c.credit,tc.teacher_id AS teacherId,t.name AS teacherName,tc.semester_id AS semesterId,s.name AS semesterName,tc.capacity,tc.usual_ratio AS usualRatio,tc.midterm_ratio AS midtermRatio,tc.final_ratio AS finalRatio,tc.status,tc.created_at AS createdAt,(SELECT COUNT(*) FROM teaching_class_student x WHERE x.teaching_class_id=tc.id) AS rosterCount,(SELECT COUNT(*) FROM score sc WHERE sc.teaching_class_id=tc.id) AS scoreCount FROM teaching_class tc JOIN course c ON c.id=tc.course_id JOIN teacher t ON t.id=tc.teacher_id JOIN semester s ON s.id=tc.semester_id WHERE tc.id=#{id}")
    Map<String, Object> findTeachingClassDetail(long id);

    @Select("<script>SELECT tc.id,tc.code,tc.course_id AS courseId,c.code AS courseCode,c.name AS courseName,c.credit,tc.teacher_id AS teacherId,t.name AS teacherName,tc.semester_id AS semesterId,s.name AS semesterName,tc.capacity,tc.usual_ratio AS usualRatio,tc.midterm_ratio AS midtermRatio,tc.final_ratio AS finalRatio,tc.status,(SELECT COUNT(*) FROM teaching_class_student x WHERE x.teaching_class_id=tc.id) AS rosterCount,(SELECT COUNT(*) FROM score sc WHERE sc.teaching_class_id=tc.id) AS scoreCount,(SELECT COUNT(*) FROM score sc WHERE sc.teaching_class_id=tc.id AND sc.status='SUBMITTED') AS submittedCount FROM teaching_class tc JOIN course c ON c.id=tc.course_id JOIN teacher t ON t.id=tc.teacher_id JOIN semester s ON s.id=tc.semester_id <where> <if test='teacherId != null'>AND tc.teacher_id=#{teacherId}</if> <if test='semesterId != null'>AND tc.semester_id=#{semesterId}</if> <if test='status != null and status != \"\"'>AND tc.status=#{status}</if> <if test='keyword != null and keyword != \"\"'>AND (tc.code LIKE CONCAT('%',#{keyword},'%') OR c.name LIKE CONCAT('%',#{keyword},'%') OR t.name LIKE CONCAT('%',#{keyword},'%'))</if> </where> ORDER BY tc.semester_id DESC,tc.id ASC LIMIT #{limit} OFFSET #{offset}</script>")
    List<Map<String, Object>> listTeachingClasses(@Param("teacherId") Long teacherId, @Param("semesterId") Long semesterId, @Param("status") String status, @Param("keyword") String keyword, @Param("limit") int limit, @Param("offset") int offset);

    @Select("<script>SELECT COUNT(*) FROM teaching_class tc JOIN course c ON c.id=tc.course_id JOIN teacher t ON t.id=tc.teacher_id <where> <if test='teacherId != null'>AND tc.teacher_id=#{teacherId}</if> <if test='semesterId != null'>AND tc.semester_id=#{semesterId}</if> <if test='status != null and status != \"\"'>AND tc.status=#{status}</if> <if test='keyword != null and keyword != \"\"'>AND (tc.code LIKE CONCAT('%',#{keyword},'%') OR c.name LIKE CONCAT('%',#{keyword},'%') OR t.name LIKE CONCAT('%',#{keyword},'%'))</if> </where></script>")
    long countTeachingClasses(@Param("teacherId") Long teacherId, @Param("semesterId") Long semesterId, @Param("status") String status, @Param("keyword") String keyword);

    @Select("SELECT tcs.student_id AS studentId,s.student_no AS studentNo,s.name,s.gender,ci.name AS className,s.status AS studentStatus,tcs.source,sc.id AS scoreId,sc.usual_score AS usualScore,sc.midterm_score AS midtermScore,sc.final_score AS finalScore,sc.total_score AS totalScore,sc.mark,sc.status,sc.reject_reason AS rejectReason,sc.version,sc.updated_at AS updatedAt FROM teaching_class_student tcs JOIN student s ON s.id=tcs.student_id JOIN class_info ci ON ci.id=s.class_id LEFT JOIN score sc ON sc.teaching_class_id=tcs.teaching_class_id AND sc.student_id=tcs.student_id WHERE tcs.teaching_class_id=#{tcId} ORDER BY s.student_no")
    List<Map<String, Object>> findRosterWithScores(long tcId);

    @Select("SELECT tcs.student_id AS studentId,s.student_no AS studentNo,s.name,s.gender,ci.name AS className,tcs.source,s.status AS studentStatus FROM teaching_class_student tcs JOIN student s ON s.id=tcs.student_id JOIN class_info ci ON ci.id=s.class_id WHERE tcs.teaching_class_id=#{tcId} ORDER BY s.student_no")
    List<Map<String, Object>> findRoster(long tcId);

    @Select("SELECT COUNT(*) FROM teaching_class_student tcs LEFT JOIN score sc ON sc.teaching_class_id=tcs.teaching_class_id AND sc.student_id=tcs.student_id WHERE tcs.teaching_class_id=#{tcId} AND sc.id IS NULL")
    long countMissingScores(long tcId);

    @Select("SELECT COUNT(*) FROM score WHERE teaching_class_id=#{tcId} AND status NOT IN ('DRAFT','REJECTED')")
    long countLockedScores(long tcId);

    @Update("UPDATE teaching_class SET status=#{status},updated_at=NOW() WHERE id=#{id}")
    int updateTeachingClassStatus(@Param("id") long id, @Param("status") String status);

    @Select("SELECT MIN(entry_start) AS entryStart,MAX(entry_end) AS entryEnd,MAX(select_end) AS selectEnd FROM semester WHERE id=#{semesterId}")
    Map<String, Object> findWindow(long semesterId);

    @Select("SELECT COUNT(*) FROM score WHERE teaching_class_id=#{tcId} AND status=#{status}")
    long countScoresByStatus(@Param("tcId") long tcId, @Param("status") String status);

    @Update("UPDATE score SET status=#{toStatus},reject_reason=#{reason},submitted_at=IF(#{toStatus}='SUBMITTED',NOW(),submitted_at),reviewed_at=IF(#{toStatus} IN ('APPROVED','REJECTED'),NOW(),reviewed_at),reviewed_by=IF(#{toStatus} IN ('APPROVED','REJECTED'),#{reviewerId},reviewed_by),version=version+1,updated_at=NOW() WHERE teaching_class_id=#{tcId} AND status=#{fromStatus}")
    int transitionScores(@Param("tcId") long tcId, @Param("fromStatus") String fromStatus, @Param("toStatus") String toStatus, @Param("reason") String reason, @Param("reviewerId") Long reviewerId);

    @Select("SELECT COUNT(*) FROM teaching_class_student WHERE teaching_class_id=#{tcId} AND student_id=#{studentId}")
    long rosterContains(@Param("tcId") long tcId, @Param("studentId") long studentId);

    @Select("SELECT COUNT(*) FROM score WHERE teaching_class_id=#{tcId} AND student_id=#{studentId}")
    long scoreExists(@Param("tcId") long tcId, @Param("studentId") long studentId);

    @Select("SELECT sc.id,tc.teacher_id AS teacherId,sc.student_id AS studentId,sc.teaching_class_id AS teachingClassId,sc.status,sc.version FROM score sc JOIN teaching_class tc ON tc.id=sc.teaching_class_id WHERE sc.id=#{id} FOR UPDATE")
    Map<String, Object> findScoreMeta(long id);

    @Update("UPDATE score SET usual_score=#{usual},midterm_score=#{mid},final_score=#{fin},total_score=#{total},mark=#{mark},version=version+1,updated_by=#{operatorId},updated_at=NOW() WHERE id=#{id} AND status='APPROVED' AND version=#{version}")
    int applyScoreChange(@Param("id") long id, @Param("usual") BigDecimal usual, @Param("mid") BigDecimal mid, @Param("fin") BigDecimal fin, @Param("total") BigDecimal total, @Param("mark") String mark, @Param("version") int version, @Param("operatorId") long operatorId);

    @org.apache.ibatis.annotations.Delete("DELETE FROM sys_role_permission WHERE role_id=#{roleId}")
    int deleteRolePermissions(long roleId);

    @org.apache.ibatis.annotations.Update("UPDATE teaching_class_student SET source='ADD' WHERE teaching_class_id=#{tcId} AND student_id=#{studentId}")
    int markRosterManual(@Param("tcId") long tcId, @Param("studentId") long studentId);

    @Update("UPDATE semester SET is_current=0 WHERE is_current=1")
    int clearCurrentSemester();

    @Select("SELECT id,name,academic_year AS academicYear,term,is_current AS isCurrent,entry_start AS entryStart,entry_end AS entryEnd,select_start AS selectStart,select_end AS selectEnd FROM semester ORDER BY id DESC")
    List<Map<String,Object>> listSemesterOptions();

    @Select("SELECT COUNT(*) FROM teaching_class_student WHERE student_id=#{studentId}")
    long countStudentRoster(long studentId);

    @Select("SELECT COUNT(*) FROM teaching_class WHERE teacher_id=#{teacherId}")
    long countTeacherClasses(long teacherId);

    @Select("SELECT COUNT(*) FROM teaching_class WHERE course_id=#{courseId}")
    long countCourseClasses(long courseId);

    @Select("SELECT COUNT(*) FROM teaching_class WHERE semester_id=#{semesterId}")
    long countSemesterClasses(long semesterId);

    @org.apache.ibatis.annotations.Delete("DELETE FROM teaching_class_clazz WHERE teaching_class_id=#{tcId}")
    int deleteClazzLinks(long tcId);

    @org.apache.ibatis.annotations.Insert("INSERT IGNORE INTO teaching_class_student(teaching_class_id,student_id,source) SELECT #{tcId},s.id,'NORMAL' FROM student s JOIN teaching_class_clazz tcc ON tcc.class_id=s.class_id WHERE tcc.teaching_class_id=#{tcId} AND s.status=1")
    int generateRosterFromClasses(long tcId);

    @Select("SELECT tcc.class_id AS classId,ci.name FROM teaching_class_clazz tcc JOIN class_info ci ON ci.id=tcc.class_id WHERE tcc.teaching_class_id=#{tcId} ORDER BY tcc.class_id")
    List<Map<String,Object>> findClazzList(long tcId);

    @Select("SELECT COUNT(*) FROM semester s JOIN teaching_class tc ON tc.semester_id=s.id WHERE tc.id=#{tcId} AND NOW() BETWEEN s.select_start AND s.select_end")
    long countSelectWindowOpen(long tcId);

    @Select("SELECT COUNT(*) FROM semester s JOIN teaching_class tc ON tc.semester_id=s.id WHERE tc.id=#{tcId} AND NOW() BETWEEN s.entry_start AND s.entry_end")
    long countEntryWindowOpen(long tcId);

    @Select("SELECT COUNT(*) FROM score WHERE teaching_class_id=#{tcId}")
    long countScores(long tcId);

    @Select("SELECT COUNT(*) FROM teaching_class_student WHERE teaching_class_id=#{tcId}")
    long countRoster(long tcId);

    @Select("SELECT tc.teacher_id AS teacherId FROM teaching_class tc WHERE tc.id=#{tcId}")
    Long findTeachingClassTeacherId(long tcId);

    @Select("SELECT id,status,version FROM score WHERE teaching_class_id=#{tcId} AND student_id=#{studentId}")
    Map<String,Object> findScoreForUpdate(@Param("tcId") long tcId,@Param("studentId") long studentId);

    @Select("SELECT t.id FROM teacher t WHERE t.user_id=#{userId}")
    Long findTeacherIdByUser(long userId);

    @Select("SELECT s.id FROM student s WHERE s.user_id=#{userId}")
    Long findStudentIdByUser(long userId);

    @org.apache.ibatis.annotations.Delete("DELETE FROM teaching_class_student WHERE teaching_class_id=#{tcId} AND student_id=#{studentId}")
    int deleteRosterStudent(@Param("tcId") long tcId,@Param("studentId") long studentId);

    @Update("UPDATE score SET usual_score=#{usual},midterm_score=#{mid},final_score=#{fin},total_score=#{total},mark=#{mark},status='DRAFT',reject_reason=NULL,version=version+1,updated_by=#{operatorId},updated_at=NOW() WHERE id=#{id} AND version=#{version} AND status IN ('DRAFT','REJECTED')")
    int saveScoreDraft(@Param("id") long id,@Param("usual") BigDecimal usual,@Param("mid") BigDecimal mid,@Param("fin") BigDecimal fin,@Param("total") BigDecimal total,@Param("mark") String mark,@Param("version") int version,@Param("operatorId") long operatorId);

    @Update("UPDATE score SET reject_reason=NULL,status='DRAFT',updated_by=#{operatorId},updated_at=NOW() WHERE teaching_class_id=#{tcId} AND status='REJECTED'")
    int reopenRejectedScores(@Param("tcId") long tcId,@Param("operatorId") long operatorId);

    @Update("UPDATE score SET status='SUBMITTED',reject_reason=NULL,submitted_at=NOW(),version=version+1,updated_by=#{operatorId},updated_at=NOW() WHERE id=#{id} AND status='DRAFT' AND version=#{version}")
    int submitScore(@Param("id") long id,@Param("version") int version,@Param("operatorId") long operatorId,@Param("submittedAt") java.time.LocalDateTime submittedAt);

    @Select("SELECT sc.id,sc.student_id AS studentId,sc.usual_score AS usualScore,sc.midterm_score AS midtermScore,sc.final_score AS finalScore,sc.total_score AS totalScore,sc.mark,sc.status,sc.version FROM score sc WHERE sc.teaching_class_id=#{tcId}")
    List<Map<String,Object>> findScoresByTc(long tcId);

    @Select("SELECT COUNT(*) FROM teaching_class_student tcs JOIN student s ON s.id=tcs.student_id LEFT JOIN score sc ON sc.teaching_class_id=tcs.teaching_class_id AND sc.student_id=tcs.student_id WHERE tcs.teaching_class_id=#{tcId} AND s.status=1 AND sc.id IS NULL")
    long countMissingActiveScores(long tcId);

    @Select("SELECT cr.id,cr.score_id AS scoreId,cr.teaching_class_id AS teachingClassId,cr.student_id AS studentId,cr.applicant_id AS applicantId,cr.applicant_name AS applicantName,cr.old_usual_score AS oldUsualScore,cr.old_midterm_score AS oldMidtermScore,cr.old_final_score AS oldFinalScore,cr.old_total_score AS oldTotalScore,cr.old_mark AS oldMark,cr.new_usual_score AS newUsualScore,cr.new_midterm_score AS newMidtermScore,cr.new_final_score AS newFinalScore,cr.new_total_score AS newTotalScore,cr.new_mark AS newMark,cr.reason,cr.attachment_name AS attachmentName,cr.attachment_path AS attachmentPath,cr.status,cr.review_comment AS reviewComment,cr.reviewer_name AS reviewerName,cr.reviewed_at AS reviewedAt,cr.created_at AS createdAt,sc.usual_score AS currentUsualScore,sc.midterm_score AS currentMidtermScore,sc.final_score AS currentFinalScore,sc.total_score AS currentTotalScore,sc.mark AS currentMark,sc.status AS scoreStatus,sc.version AS scoreVersion,tc.teacher_id AS teacherId,tc.usual_ratio AS usualRatio,tc.midterm_ratio AS midtermRatio,tc.final_ratio AS finalRatio,tc.code AS teachingClassCode,st.student_no AS studentNo,st.name AS studentName,co.name AS courseName FROM score_change_request cr JOIN score sc ON sc.id=cr.score_id JOIN teaching_class tc ON tc.id=cr.teaching_class_id JOIN student st ON st.id=cr.student_id JOIN course co ON co.id=tc.course_id WHERE cr.id=#{id} FOR UPDATE")
    Map<String,Object> lockChangeRequest(long id);
    @Select("SELECT sc.id,sc.teaching_class_id AS teachingClassId,sc.student_id AS studentId,tc.teacher_id AS teacherId,sc.usual_score AS usualScore,sc.midterm_score AS midtermScore,sc.final_score AS finalScore,sc.total_score AS totalScore,sc.mark,sc.status,sc.version,tc.usual_ratio AS usualRatio,tc.midterm_ratio AS midtermRatio,tc.final_ratio AS finalRatio FROM score sc JOIN teaching_class tc ON tc.id=sc.teaching_class_id WHERE sc.id=#{id} FOR UPDATE")
    Map<String,Object> lockScoreForChange(long id);
    @Select("SELECT COUNT(*) FROM teaching_class_student tcs JOIN student s ON s.id=tcs.student_id WHERE tcs.teaching_class_id=#{tcId} AND s.status=1")
    long countActiveRoster(long tcId);
}