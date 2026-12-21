package com.gradesystem.grade.service;

import com.gradesystem.grade.common.BusinessException;
import com.gradesystem.grade.common.PageResult;
import com.gradesystem.grade.dto.TeachingDtos.*;
import com.gradesystem.grade.mapper.CustomSqlMapper;
import com.gradesystem.grade.mapper.DynamicSqlMapper;
import com.gradesystem.grade.mapper.QuerySpec;
import com.gradesystem.grade.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class TeachingClassService {
    private final CustomSqlMapper custom; private final DynamicSqlMapper mapper;

    public PageResult<Map<String,Object>> list(LoginUser user,int page,int size,Long semesterId,String status,String keyword){
        Long teacherId = "TEACHER".equals(user.userType()) ? custom.findTeacherIdByUser(user.id()) : null;
        if ("STUDENT".equals(user.userType())) throw BusinessException.forbidden("学生无权访问教学班管理");
        page=Math.max(1,page); size=Math.min(100,Math.max(1,size)); int offset=(page-1)*size;
        return PageResult.of(custom.listTeachingClasses(teacherId,semesterId,blank(status),blank(keyword),size,offset),custom.countTeachingClasses(teacherId,semesterId,blank(status),blank(keyword)),page,size);
    }
    public Map<String,Object> detail(LoginUser user,long id){
        Map<String,Object> d=custom.findTeachingClassDetail(id); if(d==null)throw BusinessException.notFound("教学班不存在"); assertRead(user,id);
        Map<String,Object> out=new LinkedHashMap<>(d); out.put("classIds",custom.findClazzList(id).stream().map(m->((Number)m.get("classId")).longValue()).toList()); out.put("classNames",custom.findClazzList(id).stream().map(m->String.valueOf(m.get("name"))).toList());
        out.put("studentCount",custom.countRoster(id)); out.put("scoreCount",custom.countScores(id)); out.put("entryWindowOpen",custom.countEntryWindowOpen(id)>0); out.put("selectWindowOpen",custom.countSelectWindowOpen(id)>0);
        return out;
    }
    public Map<String,Object> roster(LoginUser user,long id){
        assertRead(user,id);
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("records",custom.findRoster(id)); out.put("total",custom.countRoster(id));
        return out;
    }
    @Transactional public Map<String,Object> create(LoginUser user,TeachingClassRequest r){
        if(!"ADMIN".equals(user.userType())&&!user.has("teaching:class:manage"))throw BusinessException.forbidden("无权维护教学班");
        validate(r); ensureUniqueCode(r.code(),null); checkRefs(r);
        if (r.classIds()!=null && r.classIds().size()>0 && r.classIds().size()>4) throw new BusinessException("单个教学班最多关联 4 个行政班");
        Map<String,Object> v=values(r); v.put("status","DRAFT"); v.put("created_by",user.id()); mapper.insert("teaching_class",v); long id=mapper.lastInsertId(); replaceClasses(id,r.classIds()); return Map.of("id",id);
    }
    @Transactional public void update(LoginUser user,long id,TeachingClassRequest r){
        Map<String,Object> tc=requireManage(user,id); if(!"DRAFT".equals(tc.get("status")) && custom.countScores(id)>0) throw BusinessException.conflict("已有成绩的教学班不允许修改课程、教师或比例");
        validate(r); ensureUniqueCode(r.code(),id); checkRefs(r); mapper.updateById("teaching_class",id,values(r)); if(r.classIds()!=null){ if(custom.countScores(id)>0)throw BusinessException.conflict("已有成绩后不能调整行政班来源"); replaceClasses(id,r.classIds()); }
    }
    @Transactional public Map<String,Object> publish(LoginUser user,long id){
        Map<String,Object> tc=requireManage(user,id); if(!"DRAFT".equals(tc.get("status")))throw BusinessException.conflict("仅草稿教学班可以发布"); if(custom.findClazzList(id).isEmpty())throw new BusinessException("请先关联至少一个行政班");
        custom.generateRosterFromClasses(id); long count=custom.countRoster(id); if(count==0)throw new BusinessException("所选行政班没有在读学生，无法生成名单"); if(count>((Number)tc.get("capacity")).longValue())throw new BusinessException("名单人数 "+count+" 超过教学班容量 "+tc.get("capacity"));
        custom.updateTeachingClassStatus(id,"PUBLISHED");
        audit(null,id,null,"ROSTER_GENERATE",null,"生成名单"+count+"人","发布教学班并自动从行政班生成名单",user);
        return Map.of("id",id,"rosterCount",count,"status","PUBLISHED");
    }
    @Transactional public Map<String,Object> close(LoginUser user,long id){
        Map<String,Object> tc=requireManage(user,id);
        if(!"PUBLISHED".equals(tc.get("status")))throw BusinessException.conflict("仅已发布教学班可以关闭");
        long pending=custom.countScoresByStatus(id,"SUBMITTED");
        if(pending>0)throw BusinessException.conflict("存在 "+pending+" 条待审核成绩，不能关闭教学班");
        custom.updateTeachingClassStatus(id,"CLOSED");
        audit(null,id,null,"TEACHING_CLASS_CLOSE","PUBLISHED","CLOSED","管理员关闭教学班",user);
        return Map.of("id",id,"status","CLOSED");
    }
    @Transactional public void delete(LoginUser user,long id){ Map<String,Object> tc=requireManage(user,id); if(!"DRAFT".equals(tc.get("status"))||custom.countScores(id)>0)throw BusinessException.conflict("仅从未录入成绩的草稿教学班可以删除"); mapper.deleteById("teaching_class",id); }
    @Transactional public void addRosterStudent(LoginUser user,long tcId,long studentId){
        Map<String,Object> tc=requireManage(user,tcId); if(!"PUBLISHED".equals(tc.get("status")))throw BusinessException.conflict("仅已发布教学班可以维护名单"); if(custom.countSelectWindowOpen(tcId)==0)throw BusinessException.conflict("当前不在选课/退选窗口内，不能手工加选"); if(custom.rosterContains(tcId,studentId)>0)throw BusinessException.conflict("该学生已在教学班名单中"); Map<String,Object> s=mapper.findById("student",studentId); if(s==null||((Number)s.get("status")).intValue()!=1)throw BusinessException.notFound("学生不存在或已停用"); if(custom.countRoster(tcId)>=((Number)tc.get("capacity")).longValue())throw BusinessException.conflict("教学班容量已满"); mapper.insert("teaching_class_student",Map.of("teaching_class_id",tcId,"student_id",studentId,"source","ADD"));
        audit(null,tcId,studentId,"ROSTER_ADD",null,"加入教学班名单","选课窗口内手工加选",user);
    }
    @Transactional public void removeRosterStudent(LoginUser user,long tcId,long studentId){
        Map<String,Object> tc=requireManage(user,tcId); if(!"PUBLISHED".equals(tc.get("status")))throw BusinessException.conflict("仅已发布教学班可以维护名单"); if(custom.countSelectWindowOpen(tcId)==0)throw BusinessException.conflict("当前不在选课/退选窗口内，不能退选"); if(custom.scoreExists(tcId,studentId)>0)throw BusinessException.conflict("该学生已存在成绩记录，禁止退选"); long n=custom.deleteRosterStudent(tcId,studentId); if(n==0)throw BusinessException.notFound("名单中不存在该学生");
        audit(null,tcId,studentId,"ROSTER_REMOVE","在名单中","已退选","选课窗口内手工退选",user);
    }
    private Map<String,Object> requireManage(LoginUser user,long id){ Map<String,Object> tc=custom.findTeachingClassDetail(id); if(tc==null)throw BusinessException.notFound("教学班不存在"); if("ADMIN".equals(user.userType()))return tc; if(!"TEACHER".equals(user.userType())||!user.has("teaching:class:manage"))throw BusinessException.forbidden("无权维护教学班"); Long tid=custom.findTeacherIdByUser(user.id()); if(tid==null||((Number)tc.get("teacherId")).longValue()!=tid)throw BusinessException.forbidden("只能维护本人教学班"); return tc; }
    private void assertRead(LoginUser user,long id){ if("ADMIN".equals(user.userType()))return; if("TEACHER".equals(user.userType())){Long tid=custom.findTeacherIdByUser(user.id()); Long owner=custom.findTeachingClassTeacherId(id); if(tid!=null&&Objects.equals(tid,owner))return;} throw BusinessException.forbidden("无权查看该教学班"); }
    private void validate(TeachingClassRequest r){ try{GradeCalculator.validateRatios(r.usualRatio(),r.midtermRatio(),r.finalRatio());}catch(IllegalArgumentException e){throw new BusinessException(e.getMessage());} if(r.classIds()!=null){ if(new HashSet<>(r.classIds()).size()!=r.classIds().size())throw new BusinessException("关联行政班不能重复"); for(Long cid:r.classIds())if(mapper.findById("class_info",cid)==null)throw BusinessException.notFound("行政班不存在: "+cid); } }
    private void checkRefs(TeachingClassRequest r){ if(mapper.findById("course",r.courseId())==null)throw BusinessException.notFound("课程不存在"); if(mapper.findById("teacher",r.teacherId())==null)throw BusinessException.notFound("教师不存在"); if(mapper.findById("semester",r.semesterId())==null)throw BusinessException.notFound("学期不存在"); }
    private void ensureUniqueCode(String code,Long exclude){ QuerySpec q=QuerySpec.of("id","teaching_class").and("code = ?",code.trim()); if(exclude!=null)q.and("id <> ?",exclude); if(mapper.count(q)>0)throw BusinessException.conflict("教学班代码已存在"); }
    private Map<String,Object> values(TeachingClassRequest r){ Map<String,Object> v=new LinkedHashMap<>(); v.put("code",r.code().trim());v.put("course_id",r.courseId());v.put("teacher_id",r.teacherId());v.put("semester_id",r.semesterId());v.put("capacity",r.capacity());v.put("usual_ratio",r.usualRatio());v.put("midterm_ratio",r.midtermRatio());v.put("final_ratio",r.finalRatio());return v; }
    private void replaceClasses(long id,List<Long> ids){ custom.deleteClazzLinks(id); if(ids!=null)for(Long cid:new LinkedHashSet<>(ids))mapper.insert("teaching_class_clazz",Map.of("teaching_class_id",id,"class_id",cid)); }
    private void audit(Long scoreId,Long tcId,Long studentId,String action,String before,String after,String reason,LoginUser user){
        Map<String,Object> v=new LinkedHashMap<>(); v.put("score_id",scoreId); v.put("teaching_class_id",tcId); v.put("student_id",studentId);
        v.put("action",action); v.put("before_value",before); v.put("after_value",after); v.put("reason",reason);
        v.put("operator_id",user.id()); v.put("operator_name",user.realName()); mapper.insert("score_audit_log",v);
    }
    private String blank(String s){return s==null?null:s.trim();}
}