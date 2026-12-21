package com.gradesystem.grade.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface StatsMapper {
    @Select("SELECT (SELECT COUNT(*) FROM student WHERE status=1) AS studentCount,(SELECT COUNT(*) FROM teacher WHERE status=1) AS teacherCount,(SELECT COUNT(*) FROM course) AS courseCount,(SELECT COUNT(*) FROM class_info) AS classCount,(SELECT COUNT(*) FROM teaching_class) AS teachingClassCount,(SELECT COUNT(*) FROM teaching_class tc WHERE EXISTS(SELECT 1 FROM score sc WHERE sc.teaching_class_id=tc.id AND sc.status='SUBMITTED')) AS pendingReviewCount,(SELECT COUNT(*) FROM score_change_request WHERE status='PENDING') AS pendingChangeCount,(SELECT COUNT(*) FROM score WHERE status='APPROVED') AS approvedScoreCount,(SELECT COUNT(*) FROM semester WHERE is_current=1) AS currentSemesterCount")
    Map<String,Object> adminOverview();

    @Select("SELECT COUNT(*) AS teachingClassCount,(SELECT COUNT(*) FROM teaching_class tc WHERE tc.teacher_id=#{tid} AND EXISTS(SELECT 1 FROM score sc WHERE sc.teaching_class_id=tc.id AND sc.status IN('DRAFT','REJECTED'))) AS draftClassCount,(SELECT COUNT(DISTINCT tcs.student_id) FROM teaching_class_student tcs JOIN teaching_class tc ON tc.id=tcs.teaching_class_id WHERE tc.teacher_id=#{tid}) AS studentCount,(SELECT COUNT(*) FROM score sc JOIN teaching_class tc ON tc.id=sc.teaching_class_id WHERE tc.teacher_id=#{tid} AND sc.status IN('SUBMITTED','APPROVED')) AS submittedScoreCount,(SELECT COUNT(*) FROM score sc JOIN teaching_class tc ON tc.id=sc.teaching_class_id WHERE tc.teacher_id=#{tid} AND sc.status='APPROVED') AS approvedScoreCount,(SELECT COUNT(*) FROM score_change_request cr JOIN teaching_class tc ON tc.id=cr.teaching_class_id WHERE tc.teacher_id=#{tid} AND cr.status='PENDING') AS pendingChangeCount FROM teaching_class t WHERE t.teacher_id=#{tid}")
    Map<String,Object> teacherOverview(long tid);

    @Select("SELECT COUNT(*) AS courseCount,COALESCE(SUM(sc.total_score IS NOT NULL),0) AS scoredCourseCount,COALESCE(ROUND(AVG(CASE WHEN sc.total_score IS NOT NULL THEN sc.total_score END),2),0) AS averageScore,COALESCE(SUM(sc.total_score>=60 AND sc.mark='NORMAL'),0) AS passCount,COALESCE(SUM(sc.total_score IS NOT NULL),0) AS countForPass FROM score sc WHERE sc.student_id=#{sid} AND sc.status='APPROVED'")
    Map<String,Object> studentOverview(long sid);

    @Select("<script>SELECT sc.id,co.id AS courseId,co.code AS courseCode,co.name AS courseName,co.credit,tc.id AS teachingClassId,tc.code AS teachingClassCode,t.id AS teacherId,t.name AS teacherName,se.id AS semesterId,se.name AS semesterName,sc.student_id AS studentId,st.class_id AS classId,ci.name AS className,sc.total_score AS totalScore,sc.mark,sc.status FROM score sc JOIN student st ON st.id=sc.student_id JOIN class_info ci ON ci.id=st.class_id JOIN teaching_class tc ON tc.id=sc.teaching_class_id JOIN course co ON co.id=tc.course_id JOIN teacher t ON t.id=tc.teacher_id JOIN semester se ON se.id=tc.semester_id WHERE sc.status='APPROVED' <if test='semesterId != null'>AND tc.semester_id=#{semesterId}</if> <if test='courseId != null'>AND tc.course_id=#{courseId}</if> <if test='teacherId != null'>AND tc.teacher_id=#{teacherId}</if> <if test='classId != null'>AND st.class_id=#{classId}</if> <if test='tcId != null'>AND tc.id=#{tcId}</if> <if test='studentId != null'>AND sc.student_id=#{studentId}</if> ORDER BY se.id,co.id,tc.id,sc.student_id</script>")
    List<Map<String,Object>> approvedRows(@Param("semesterId") Long semesterId,@Param("courseId") Long courseId,@Param("teacherId") Long teacherId,@Param("classId") Long classId,@Param("tcId") Long tcId,@Param("studentId") Long studentId);

    @Select("<script>SELECT se.id AS semesterId,se.name AS semesterName,se.academic_year AS academicYear,se.term,COUNT(sc.id) AS studentCount,COALESCE(ROUND(AVG(sc.total_score),2),0) AS avgScore,COALESCE(ROUND(SUM(CASE WHEN sc.total_score&gt;=60 AND sc.mark='NORMAL' THEN 100 ELSE 0 END)/NULLIF(COUNT(sc.id),0),1),0) AS passRate FROM score sc JOIN teaching_class tc ON tc.id=sc.teaching_class_id JOIN semester se ON se.id=tc.semester_id WHERE sc.status='APPROVED' AND sc.total_score IS NOT NULL <if test='teacherId != null'>AND tc.teacher_id=#{teacherId}</if> <if test='studentId != null'>AND sc.student_id=#{studentId}</if> GROUP BY se.id,se.name,se.academic_year,se.term ORDER BY se.id</script>")
    List<Map<String,Object>> trend(@Param("teacherId") Long teacherId,@Param("studentId") Long studentId);
}
