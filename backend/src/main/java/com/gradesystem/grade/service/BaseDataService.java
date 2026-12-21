package com.gradesystem.grade.service;

import com.gradesystem.grade.common.BusinessException;
import com.gradesystem.grade.common.PageResult;
import com.gradesystem.grade.dto.BaseDtos.*;
import com.gradesystem.grade.mapper.CustomSqlMapper;
import com.gradesystem.grade.mapper.DynamicSqlMapper;
import com.gradesystem.grade.mapper.QuerySpec;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class BaseDataService {
    private final DynamicSqlMapper mapper; private final CustomSqlMapper custom; private final PasswordEncoder encoder;

    public PageResult<Map<String,Object>> list(String type,int page,int size,String keyword,Long filterId){
        String select, from, order; Object[] likeCols;
        switch(type){
            case "colleges" -> { select="c.id,c.code,c.name,c.description,c.created_at AS createdAt"; from="college c"; order="c.id"; }
            case "majors" -> { select="m.id,m.college_id AS collegeId,c.name AS collegeName,m.code,m.name,m.duration"; from="major m JOIN college c ON c.id=m.college_id"; order="m.id"; }
            case "classes" -> { select="ci.id,ci.major_id AS majorId,m.name AS majorName,m.college_id AS collegeId,c.name AS collegeName,ci.code,ci.name,ci.grade,(SELECT COUNT(*) FROM student s WHERE s.class_id=ci.id) AS studentCount"; from="class_info ci JOIN major m ON m.id=ci.major_id JOIN college c ON c.id=m.college_id"; order="ci.id"; }
            case "students" -> { select="s.id,s.student_no AS studentNo,s.name,s.gender,s.class_id AS classId,ci.name AS className,m.name AS majorName,c.name AS collegeName,s.enrollment_year AS enrollmentYear,s.phone,s.email,s.status,u.username"; from="student s JOIN class_info ci ON ci.id=s.class_id JOIN major m ON m.id=ci.major_id JOIN college c ON c.id=m.college_id JOIN sys_user u ON u.id=s.user_id"; order="s.id"; }
            case "teachers" -> { select="t.id,t.teacher_no AS teacherNo,t.name,t.gender,t.college_id AS collegeId,c.name AS collegeName,t.title,t.phone,t.email,t.status,u.username"; from="teacher t JOIN college c ON c.id=t.college_id JOIN sys_user u ON u.id=t.user_id"; order="t.id"; }
            case "courses" -> { select="co.id,co.code,co.name,co.college_id AS collegeId,c.name AS collegeName,co.credit,co.hours,co.course_type AS courseType,co.exam_type AS examType"; from="course co JOIN college c ON c.id=co.college_id"; order="co.id"; }
            case "semesters" -> { select="se.id,se.academic_year AS academicYear,se.term,se.name,se.start_date AS startDate,se.end_date AS endDate,se.select_start AS selectStart,se.select_end AS selectEnd,se.entry_start AS entryStart,se.entry_end AS entryEnd,se.is_current AS isCurrent,(SELECT COUNT(*) FROM teaching_class tc WHERE tc.semester_id=se.id) AS classCount"; from="semester se"; order="se.id DESC"; }
            default -> throw BusinessException.notFound("未知基础数据类型");
        }
        QuerySpec q=QuerySpec.of(select,from).order(order).page(page,size);
        String alias=switch(type){case "colleges"->"c";case "majors"->"m";case "classes"->"ci";case "students"->"s";case "teachers"->"t";case "courses"->"co";default->"se";};
        if(keyword!=null&&!keyword.isBlank()){ String k="%"+keyword.trim()+"%"; String cond=switch(type){case "colleges"->alias+".code LIKE ? OR "+alias+".name LIKE ?";case "majors","classes"->alias+".code LIKE ? OR "+alias+".name LIKE ?";case "students"->alias+".student_no LIKE ? OR "+alias+".name LIKE ? OR u.username LIKE ?";case "teachers"->alias+".teacher_no LIKE ? OR "+alias+".name LIKE ? OR u.username LIKE ?";case "courses"->alias+".code LIKE ? OR "+alias+".name LIKE ?";default->alias+".name LIKE ? OR "+alias+".academic_year LIKE ?";}; q.and("("+cond+")",Collections.nCopies(cond.split("\\?",-1).length-1,k).toArray()); }
        if(filterId!=null){ switch(type){case "majors"->q.and("m.college_id = ?",filterId);case "classes"->q.and("ci.major_id = ?",filterId);case "students"->q.and("s.class_id = ?",filterId);case "teachers"->q.and("t.college_id = ?",filterId);case "courses"->q.and("co.college_id = ?",filterId);default->{}} }
        return PageResult.of(mapper.selectList(q),mapper.count(q),q.page,q.size);
    }

    @Transactional public Map<String,Object> create(String type,Object req){
        if(req instanceof CollegeRequest r){ ensureUnique("college","code",r.code(),null,"学院代码已存在"); return insert("college",mapOf("code",r.code().trim(),"name",r.name().trim(),"description",r.description())); }
        if(req instanceof MajorRequest r){ requireRef("college",r.collegeId()); ensureUnique("major","code",r.code(),null,"专业代码已存在"); return insert("major",mapOf("college_id",r.collegeId(),"code",r.code().trim(),"name",r.name().trim(),"duration",r.duration())); }
        if(req instanceof ClassRequest r){ requireRef("major",r.majorId()); ensureUnique("class_info","code",r.code(),null,"行政班代码已存在"); return insert("class_info",mapOf("major_id",r.majorId(),"code",r.code().trim(),"name",r.name().trim(),"grade",r.grade())); }
        if(req instanceof StudentRequest r){ return createStudent(r); }
        if(req instanceof TeacherRequest r){ return createTeacher(r); }
        if(req instanceof CourseRequest r){ requireRef("college",r.collegeId()); ensureUnique("course","code",r.code(),null,"课程代码已存在"); return insert("course",mapOf("code",r.code().trim(),"name",r.name().trim(),"college_id",r.collegeId(),"credit",r.credit(),"hours",r.hours(),"course_type",r.courseType(),"exam_type",r.examType())); }
        if(req instanceof SemesterRequest r){ return createSemester(r); }
        throw new BusinessException("不支持的数据类型");
    }

    @Transactional public void update(String type,long id,Object req){
        ensureExists(type,id);
        if(req instanceof CollegeRequest r){ ensureUnique("college","code",r.code(),id,"学院代码已存在"); mapper.updateById("college",id,mapOf("code",r.code().trim(),"name",r.name().trim(),"description",r.description())); return; }
        if(req instanceof MajorRequest r){ requireRef("college",r.collegeId()); ensureUnique("major","code",r.code(),id,"专业代码已存在"); mapper.updateById("major",id,mapOf("college_id",r.collegeId(),"code",r.code().trim(),"name",r.name().trim(),"duration",r.duration())); return; }
        if(req instanceof ClassRequest r){ requireRef("major",r.majorId()); ensureUnique("class_info","code",r.code(),id,"行政班代码已存在"); mapper.updateById("class_info",id,mapOf("major_id",r.majorId(),"code",r.code().trim(),"name",r.name().trim(),"grade",r.grade())); return; }
        if(req instanceof StudentRequest r){ Map<String,Object> old=mapper.findById("student",id); long uid=((Number)old.get("user_id")).longValue(); int status=r.status()==null?((Number)old.get("status")).intValue():r.status(); ensureUnique("student","student_no",r.studentNo(),id,"学号已存在"); requireRef("class_info",r.classId()); mapper.updateById("sys_user",uid,mapOf("real_name",r.name().trim(),"phone",blank(r.phone()),"email",blank(r.email()),"status",status)); mapper.updateById("student",id,mapOf("student_no",r.studentNo().trim(),"name",r.name().trim(),"gender",r.gender(),"class_id",r.classId(),"enrollment_year",r.enrollmentYear(),"phone",blank(r.phone()),"email",blank(r.email()),"status",status)); return; }
        if(req instanceof TeacherRequest r){ requireRef("college",r.collegeId()); Map<String,Object> old=mapper.findById("teacher",id); long uid=((Number)old.get("user_id")).longValue(); int status=r.status()==null?((Number)old.get("status")).intValue():r.status(); ensureUnique("teacher","teacher_no",r.teacherNo(),id,"工号已存在"); mapper.updateById("sys_user",uid,mapOf("real_name",r.name().trim(),"phone",blank(r.phone()),"email",blank(r.email()),"status",status)); mapper.updateById("teacher",id,mapOf("teacher_no",r.teacherNo().trim(),"name",r.name().trim(),"gender",r.gender(),"college_id",r.collegeId(),"title",r.title().trim(),"phone",blank(r.phone()),"email",blank(r.email()),"status",status)); return; }
        if(req instanceof CourseRequest r){ requireRef("college",r.collegeId()); ensureUnique("course","code",r.code(),id,"课程代码已存在"); mapper.updateById("course",id,mapOf("code",r.code().trim(),"name",r.name().trim(),"college_id",r.collegeId(),"credit",r.credit(),"hours",r.hours(),"course_type",r.courseType(),"exam_type",r.examType())); return; }
        if(req instanceof SemesterRequest r){ Map<String,Object> old=mapper.findById("semester",id); validateSemester(r,id); Map<String,Object> v=semesterValues(r); boolean wasCurrent=((Number)old.get("is_current")).intValue()==1; if(r.isCurrent()!=null){ if(r.isCurrent()==0&&wasCurrent)throw BusinessException.conflict("当前学期不能直接取消，请先将其他学期设为当前学期"); if(r.isCurrent()==1&&!wasCurrent)custom.clearCurrentSemester(); v.put("is_current",r.isCurrent()); } mapper.updateById("semester",id,v); return; }
    }

    @Transactional public void delete(String type,long id){
        String table=tableOf(type); ensureExists(type,id);
        if("college".equals(table)){ if(mapper.count(QuerySpec.of("*","major").and("college_id = ?",id))>0||mapper.count(QuerySpec.of("*","teacher").and("college_id = ?",id))>0||mapper.count(QuerySpec.of("*","course").and("college_id = ?",id))>0)throw BusinessException.conflict("该学院下存在专业、教师或课程，不能删除"); }
        if("major".equals(table)){ if(mapper.count(QuerySpec.of("*","class_info").and("major_id = ?",id))>0)throw BusinessException.conflict("该专业下存在行政班，不能删除"); }
        if("class_info".equals(table)){ if(mapper.count(QuerySpec.of("*","student").and("class_id = ?",id))>0||mapper.count(QuerySpec.of("*","teaching_class_clazz").and("class_id = ?",id))>0)throw BusinessException.conflict("该行政班下存在学生或已被教学班引用，不能删除"); }
        if("student".equals(table)){ if(custom.countStudentRoster(id)>0)throw BusinessException.conflict("该学生已有教学班名单或成绩记录，不能删除，可改为停用"); Map<String,Object> s=mapper.findById("student",id); mapper.deleteById("student",id); long uid=((Number)s.get("user_id")).longValue(); mapper.deleteById("sys_user",uid); return; }
        if("teacher".equals(table)){ if(custom.countTeacherClasses(id)>0)throw BusinessException.conflict("该教师已有教学班，不能删除，可改为停用"); Map<String,Object> t=mapper.findById("teacher",id); mapper.deleteById("teacher",id); long uid=((Number)t.get("user_id")).longValue(); mapper.deleteById("sys_user",uid); return; }
        if("course".equals(table)&&custom.countCourseClasses(id)>0)throw BusinessException.conflict("该课程已有教学班，不能删除");
        if("semester".equals(table)&&custom.countSemesterClasses(id)>0)throw BusinessException.conflict("该学期已有教学班，不能删除");
        mapper.deleteById(table,id);
    }

    public Map<String,Object> options(){ Map<String,Object> o=new LinkedHashMap<>(); o.put("colleges",mapper.selectList(QuerySpec.of("id,code,name","college").order("id").unpaged(1000))); o.put("majors",mapper.selectList(QuerySpec.of("id,college_id AS collegeId,code,name","major").order("id").unpaged(1000))); o.put("classes",mapper.selectList(QuerySpec.of("id,major_id AS majorId,code,name,grade","class_info").order("id").unpaged(1000))); o.put("teachers",mapper.selectList(QuerySpec.of("id,teacher_no AS teacherNo,name,college_id AS collegeId,title","teacher").order("id").unpaged(1000))); o.put("courses",mapper.selectList(QuerySpec.of("id,code,name,college_id AS collegeId,credit,course_type AS courseType","course").order("id").unpaged(1000))); o.put("semesters",custom.listSemesterOptions()); o.put("students",mapper.selectList(QuerySpec.of("id,student_no AS studentNo,name,class_id AS classId","student").order("id").unpaged(1000))); return o; }

    private Map<String,Object> createStudent(StudentRequest r){ if(mapper.count(QuerySpec.of("*","student").and("student_no = ?",r.studentNo().trim()))>0)throw BusinessException.conflict("学号已存在"); requireRef("class_info",r.classId()); String username=uniqueUsername("s"+r.studentNo().trim().toLowerCase()); String password="Student@123"; Map<String,Object> u=mapOf("username",username,"password",encoder.encode(password),"real_name",r.name().trim(),"user_type","STUDENT","phone",blank(r.phone()),"email",blank(r.email()),"status",r.status()==null?1:r.status()); mapper.insert("sys_user",u); long uid=mapper.lastInsertId(); mapper.insert("sys_user_role",Map.of("user_id",uid,"role_id",3)); mapper.insert("student",mapOf("user_id",uid,"student_no",r.studentNo().trim(),"name",r.name().trim(),"gender",r.gender(),"class_id",r.classId(),"enrollment_year",r.enrollmentYear(),"phone",blank(r.phone()),"email",blank(r.email()),"status",r.status()==null?1:r.status())); Map<String,Object> out=mapOf("id",mapper.lastInsertId(),"username",username,"initialPassword",password); return out; }
    private Map<String,Object> createTeacher(TeacherRequest r){ if(mapper.count(QuerySpec.of("*","teacher").and("teacher_no = ?",r.teacherNo().trim()))>0)throw BusinessException.conflict("工号已存在"); requireRef("college",r.collegeId()); String username=uniqueUsername("t"+r.teacherNo().trim().toLowerCase()); String password="Teacher@123"; Map<String,Object> u=mapOf("username",username,"password",encoder.encode(password),"real_name",r.name().trim(),"user_type","TEACHER","phone",blank(r.phone()),"email",blank(r.email()),"status",r.status()==null?1:r.status()); mapper.insert("sys_user",u); long uid=mapper.lastInsertId(); mapper.insert("sys_user_role",Map.of("user_id",uid,"role_id",2)); mapper.insert("teacher",mapOf("user_id",uid,"teacher_no",r.teacherNo().trim(),"name",r.name().trim(),"gender",r.gender(),"college_id",r.collegeId(),"title",r.title().trim(),"phone",blank(r.phone()),"email",blank(r.email()),"status",r.status()==null?1:r.status())); return mapOf("id",mapper.lastInsertId(),"username",username,"initialPassword",password); }
    private String uniqueUsername(String base){ String u=base.length()>28?base.substring(0,28):base; int n=1; while(mapper.count(QuerySpec.of("*","sys_user").and("username = ?",u))>0){u=(base.length()>24?base.substring(0,24):base)+(++n);} return u; }
    private Map<String,Object> createSemester(SemesterRequest r){ validateSemester(r,null); int current=r.isCurrent()==null?0:r.isCurrent(); if(current==1)custom.clearCurrentSemester(); Map<String,Object> v=semesterValues(r); v.put("is_current",current); mapper.insert("semester",v); return mapOf("id",mapper.lastInsertId()); }
    private void validateSemester(SemesterRequest r,Long excludeId){ int start=Integer.parseInt(r.academicYear().substring(0,4)), end=Integer.parseInt(r.academicYear().substring(5)); if(end<=start)throw new BusinessException("学年结束年份必须晚于开始年份"); if(!r.endDate().isAfter(r.startDate()))throw new BusinessException("学期结束日期必须晚于开始日期"); if(!r.selectEnd().isAfter(r.selectStart()))throw new BusinessException("选课结束时间必须晚于开始时间"); if(!r.entryEnd().isAfter(r.entryStart()))throw new BusinessException("录入结束时间必须晚于开始时间"); if(r.isCurrent()!=null&&r.isCurrent()!=0&&r.isCurrent()!=1)throw new BusinessException("当前学期标记不合法"); QuerySpec dup=QuerySpec.of("*","semester").and("academic_year = ?",r.academicYear()).and("term = ?",r.term()); if(excludeId!=null)dup.and("id <> ?",excludeId); if(mapper.count(dup)>0)throw BusinessException.conflict("该学年学期已存在"); }
    private Map<String,Object> semesterValues(SemesterRequest r){ return mapOf("academic_year",r.academicYear(),"term",r.term(),"name",r.name().trim(),"start_date",r.startDate(),"end_date",r.endDate(),"select_start",r.selectStart(),"select_end",r.selectEnd(),"entry_start",r.entryStart(),"entry_end",r.entryEnd()); }
    private Map<String,Object> insert(String table,Map<String,Object> v){ mapper.insert(table,v); return mapOf("id",mapper.lastInsertId()); }
    private void requireRef(String table,long id){ if(mapper.findById(table,id)==null)throw BusinessException.notFound("关联的"+table+"记录不存在"); }
    private void ensureUnique(String table,String column,String value,Long excludeId,String message){ QuerySpec q=QuerySpec.of("*",table).and(column+" = ?",value.trim()); if(excludeId!=null)q.and("id <> ?",excludeId); if(mapper.count(q)>0)throw BusinessException.conflict(message); }
    private void ensureExists(String type,long id){ if(mapper.findById(tableOf(type),id)==null)throw BusinessException.notFound("记录不存在"); }
    private String tableOf(String type){ return switch(type){case "colleges"->"college";case "majors"->"major";case "classes"->"class_info";case "students"->"student";case "teachers"->"teacher";case "courses"->"course";case "semesters"->"semester";default->throw BusinessException.notFound("未知数据类型");}; }
    private String blank(String s){ return s==null?"":s.trim(); }
    private Map<String,Object> mapOf(Object... kv){ Map<String,Object> m=new LinkedHashMap<>(); for(int i=0;i<kv.length;i+=2)m.put(String.valueOf(kv[i]),kv[i+1]); return m; }
}