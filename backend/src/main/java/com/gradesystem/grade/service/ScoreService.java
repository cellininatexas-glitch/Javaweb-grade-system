package com.gradesystem.grade.service;

import com.gradesystem.grade.common.BusinessException;
import com.gradesystem.grade.common.PageResult;
import com.gradesystem.grade.dto.ScoreDtos.*;
import com.gradesystem.grade.mapper.CustomSqlMapper;
import com.gradesystem.grade.mapper.DynamicSqlMapper;
import com.gradesystem.grade.mapper.QuerySpec;
import com.gradesystem.grade.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ScoreService {
    private final CustomSqlMapper custom; private final DynamicSqlMapper mapper;
    public static final BigDecimal ZERO=new BigDecimal("0.00");

    public Map<String,Object> entry(LoginUser user,long tcId){
        Map<String,Object> tc=requireOwnTeacher(user,tcId);
        List<Map<String,Object>> rows=custom.findRosterWithScores(tcId);
        long missing=rows.stream().filter(r->r.get("scoreId")==null).count();
        boolean locked=custom.countLockedScores(tcId)>0;
        Map<String,Object> out=new LinkedHashMap<>(); out.put("teachingClass",tc); out.put("rows",rows); out.put("rosterCount",rows.size()); out.put("enteredCount",rows.size()-missing); out.put("missingCount",missing); out.put("entryWindowOpen",custom.countEntryWindowOpen(tcId)>0); out.put("editable",!locked&&custom.countEntryWindowOpen(tcId)>0&&!"CLOSED".equals(tc.get("status")));
        return out;
    }
    @Transactional public Map<String,Object> save(LoginUser user,long tcId,ScoreBatch batch){
        Map<String,Object> tc=requireOwnTeacher(user,tcId); if(custom.countEntryWindowOpen(tcId)==0)throw BusinessException.conflict("当前不在成绩录入窗口内，不能保存"); if(!"PUBLISHED".equals(tc.get("status")))throw BusinessException.conflict("仅已发布教学班可以录入成绩"); if(custom.countLockedScores(tcId)>0)throw BusinessException.conflict("成绩已提交或已审核，不能修改");
        if(custom.countScoresByStatus(tcId,"REJECTED")>0)custom.reopenRejectedScores(tcId,user.id());
        BigDecimal ur=dec(tc.get("usualRatio")),mr=dec(tc.get("midtermRatio")),fr=dec(tc.get("finalRatio")); int saved=0;
        for(ScoreItem item:batch.scores()){
            if(custom.rosterContains(tcId,item.studentId())==0)throw BusinessException.forbidden("学生不在该教学班名单中，禁止录入");
            String mark=item.mark()==null||item.mark().isBlank()?"NORMAL":item.mark();
            BigDecimal total=draftTotal(item.usualScore(),item.midtermScore(),item.finalScore(),ur,mr,fr,mark);
            Map<String,Object> old=custom.findScoreForUpdate(tcId,item.studentId());
            if(old!=null){ String st=String.valueOf(old.get("status")); if(!Set.of("DRAFT","REJECTED").contains(st))throw BusinessException.conflict("成绩状态已变化，请刷新后重试"); int version=((Number)old.get("version")).intValue(); if(item.version()!=null&&item.version()!=version)throw BusinessException.conflict("成绩已被其他会话修改，请刷新后重试"); long id=((Number)old.get("id")).longValue(); if(custom.saveScoreDraft(id,item.usualScore(),item.midtermScore(),item.finalScore(),total,mark,version,user.id())!=1)throw BusinessException.conflict("成绩保存冲突，请刷新后重试"); }
            else { Map<String,Object> v=new LinkedHashMap<>(); v.put("teaching_class_id",tcId);v.put("student_id",item.studentId());v.put("usual_score",item.usualScore());v.put("midterm_score",item.midtermScore());v.put("final_score",item.finalScore());v.put("total_score",total);v.put("mark",mark);v.put("status","DRAFT");v.put("version",0);v.put("created_by",user.id());v.put("updated_by",user.id()); mapper.insert("score",v); }
            saved++;
        }
        audit(null,tcId,null,"SAVE","DRAFT","DRAFT","保存成绩草稿 "+saved+" 条",user,null);
        return Map.of("saved",saved,"updatedAt",LocalDateTime.now());
    }
    @Transactional public Map<String,Object> submit(LoginUser user,long tcId){
        Map<String,Object> tc=requireOwnTeacher(user,tcId); if(!"PUBLISHED".equals(tc.get("status")))throw BusinessException.conflict("仅已发布教学班可以提交成绩"); if(custom.countEntryWindowOpen(tcId)==0)throw BusinessException.conflict("当前不在成绩录入窗口内，不能提交"); if(custom.countLockedScores(tcId)>0)throw BusinessException.conflict("该教学班已提交或审核，不能重复提交");
        long roster=custom.countActiveRoster(tcId), missing=custom.countMissingActiveScores(tcId); if(roster==0)throw new BusinessException("教学班没有在读学生名单"); if(missing>0)throw new BusinessException("尚有 "+missing+" 名学生未录入成绩，不能提交");
        BigDecimal ur=dec(tc.get("usualRatio")),mr=dec(tc.get("midtermRatio")),fr=dec(tc.get("finalRatio")); List<Map<String,Object>> rows=custom.findScoresByTc(tcId);
        Map<Long,Map<String,Object>> rosterMap=new HashMap<>(); for(Map<String,Object> row:custom.findRosterWithScores(tcId))rosterMap.put(((Number)row.get("studentId")).longValue(),row);
        for(Map<String,Object> s:rows){ long sid=((Number)s.get("studentId")).longValue(); Map<String,Object> rr=rosterMap.get(sid); if(rr==null||((Number)rr.get("studentStatus")).intValue()!=1)continue; String mark=String.valueOf(s.get("mark")); BigDecimal computed; try{ computed=GradeCalculator.compute(dec(s.get("usualScore")),dec(s.get("midtermScore")),dec(s.get("finalScore")),ur,mr,fr,mark); }catch(IllegalArgumentException e){ throw new BusinessException("学生 "+rr.get("studentNo")+"："+e.getMessage()); } if(!equalsScore(computed,dec(s.get("totalScore"))))throw BusinessException.conflict("成绩计算结果发生偏差，请重新保存后提交"); }
        int changed=0; for(Map<String,Object> s:rows){ if(!"DRAFT".equals(s.get("status")))throw BusinessException.conflict("存在非草稿成绩，请刷新后重试"); int ver=((Number)s.get("version")).intValue(); if(custom.submitScore(((Number)s.get("id")).longValue(),ver,user.id(),LocalDateTime.now())!=1)throw BusinessException.conflict("提交时成绩版本已变化，请刷新后重试"); changed++; }
        custom.updateTeachingClassStatus(tcId,"PUBLISHED"); // 教学班状态保持已发布，冻结由成绩状态控制
        audit(null,tcId,null,"SUBMIT","DRAFT","SUBMITTED","提交 "+changed+" 条成绩审核",user,null);
        return Map.of("submitted",changed,"status","SUBMITTED");
    }
    public PageResult<Map<String,Object>> reviewPending(int page,int size){ int p=Math.max(1,page),s=Math.min(100,Math.max(1,size)); QuerySpec q=reviewQuery().order("tc.semester_id DESC,tc.id DESC").page(p,s); return PageResult.of(mapper.selectList(q),mapper.count(q),p,s); }
    @Transactional public void approve(LoginUser user,long tcId,String comment){
        requireReviewer(user); Map<String,Object> tc=custom.findTeachingClassDetail(tcId); if(tc==null)throw BusinessException.notFound("教学班不存在"); long total=custom.countScores(tcId), submitted=custom.countScoresByStatus(tcId,"SUBMITTED"); if(total==0||submitted!=total)throw BusinessException.conflict("该教学班不存在完整的待审核成绩"); if(custom.countMissingActiveScores(tcId)>0)throw BusinessException.conflict("存在未录入成绩的在读学生，不能通过审核");
        if(custom.transitionScores(tcId,"SUBMITTED","APPROVED",null,user.id())!=total)throw BusinessException.conflict("审核状态已变化，请刷新后重试"); audit(null,tcId,null,"APPROVE","SUBMITTED","APPROVED",comment==null||comment.isBlank()?"成绩审核通过":comment.trim(),user,null);
    }
    @Transactional public void reject(LoginUser user,long tcId,String reason){
        requireReviewer(user); Map<String,Object> tc=custom.findTeachingClassDetail(tcId); if(tc==null)throw BusinessException.notFound("教学班不存在"); long total=custom.countScores(tcId), submitted=custom.countScoresByStatus(tcId,"SUBMITTED"); if(total==0||submitted!=total)throw BusinessException.conflict("该教学班不存在完整的待审核成绩"); if(custom.transitionScores(tcId,"SUBMITTED","REJECTED",reason.trim(),user.id())!=total)throw BusinessException.conflict("审核状态已变化，请刷新后重试"); audit(null,tcId,null,"REJECT","SUBMITTED","REJECTED",reason.trim(),user,null);
    }
    public PageResult<Map<String,Object>> search(LoginUser user,int page,int size,Long semesterId,Long tcId,String keyword,String status,String mark,BigDecimal minTotal,BigDecimal maxTotal,String sortBy,String sortDir){ return searchInternal(user,page,size,semesterId,tcId,keyword,status,mark,minTotal,maxTotal,sortBy,sortDir,false); }
    public List<Map<String,Object>> searchAll(LoginUser user,Long semesterId,Long tcId,String keyword,String status,String mark,BigDecimal minTotal,BigDecimal maxTotal){ return mapper.selectList(queryScores(user,semesterId,tcId,keyword,status,mark,minTotal,maxTotal,"id","desc",false).unpaged(20000)).stream().map(this::decorate).toList(); }
    public Map<String,Object> get(LoginUser user,long id){ QuerySpec q=queryScores(user,null,null,null,null,null,null,null,"id","desc",false).and("sc.id = ?",id).unpaged(1); List<Map<String,Object>> list=mapper.selectList(q); if(list.isEmpty())throw BusinessException.forbidden("无权访问该成绩或成绩不存在"); return decorate(list.get(0)); }
    public Map<String,Object> mySummary(LoginUser user,Long semesterId){ if(!"STUDENT".equals(user.userType()))throw BusinessException.forbidden("仅学生可查看本人 GPA 汇总"); Long sid=custom.findStudentIdByUser(user.id()); List<Map<String,Object>> rows=mapper.selectList(queryScores(user,semesterId,null,null,"APPROVED",null,null,null,"id","desc",false).unpaged(20000)).stream().map(this::decorate).toList(); List<GradeCalculator.GpaItem> items=new ArrayList<>(); List<Map<String,Object>> detail=new ArrayList<>(); for(Map<String,Object> r:rows){ if(r.get("totalScore")!=null){items.add(new GradeCalculator.GpaItem(dec(r.get("credit")),dec(r.get("totalScore"))));} Map<String,Object> c=new LinkedHashMap<>(r); c.put("gradePoint",GradeCalculator.gradePoint(dec(r.get("totalScore")))); detail.add(c); } GradeCalculator.GpaResult g=GradeCalculator.gpa(items); Map<String,Object> out=new LinkedHashMap<>(); out.put("gpa",g.gpa());out.put("weightedAverage",g.weightedAverage());out.put("earnedCredits",g.earnedCredits());out.put("courseCount",rows.size());out.put("items",detail); out.put("studentId",sid); return out; }
    private PageResult<Map<String,Object>> searchInternal(LoginUser user,int page,int size,Long semesterId,Long tcId,String keyword,String status,String mark,BigDecimal minTotal,BigDecimal maxTotal,String sortBy,String sortDir,boolean noRole){ page=Math.max(1,page);size=Math.min(100,Math.max(1,size)); QuerySpec q=queryScores(user,semesterId,tcId,keyword,status,mark,minTotal,maxTotal,sortBy,sortDir,noRole).page(page,size); List<Map<String,Object>> rows=mapper.selectList(q).stream().map(this::decorate).toList(); return PageResult.of(rows,mapper.count(q),page,size); }
    private QuerySpec queryScores(LoginUser user,Long semesterId,Long tcId,String keyword,String status,String mark,BigDecimal minTotal,BigDecimal maxTotal,String sortBy,String sortDir,boolean noRole){
        String sel="sc.id,sc.teaching_class_id AS teachingClassId,tc.code AS teachingClassCode,st.id AS studentId,st.student_no AS studentNo,st.name AS studentName,co.id AS courseId,co.code AS courseCode,co.name AS courseName,co.credit,t.id AS teacherId,t.name AS teacherName,se.id AS semesterId,se.name AS semesterName,se.academic_year AS academicYear,se.term,sc.usual_score AS usualScore,sc.midterm_score AS midtermScore,sc.final_score AS finalScore,sc.total_score AS totalScore,sc.mark,sc.status,sc.reject_reason AS rejectReason,sc.version,sc.updated_at AS updatedAt";
        QuerySpec q=QuerySpec.of(sel,"score sc JOIN student st ON st.id=sc.student_id JOIN teaching_class tc ON tc.id=sc.teaching_class_id JOIN course co ON co.id=tc.course_id JOIN teacher t ON t.id=tc.teacher_id JOIN semester se ON se.id=tc.semester_id");
        if(!noRole){ if("STUDENT".equals(user.userType())){ Long sid=custom.findStudentIdByUser(user.id()); if(sid==null)throw BusinessException.forbidden("学生档案未绑定"); q.and("st.id = ?",sid).and("sc.status = 'APPROVED'"); } else if("TEACHER".equals(user.userType())){ Long tid=custom.findTeacherIdByUser(user.id()); if(tid==null)throw BusinessException.forbidden("教师档案未绑定"); q.and("tc.teacher_id = ?",tid); } }
        if(semesterId!=null)q.and("tc.semester_id = ?",semesterId); if(tcId!=null)q.and("tc.id = ?",tcId); if(keyword!=null&&!keyword.isBlank()){String k="%"+keyword.trim()+"%";q.and("(st.student_no LIKE ? OR st.name LIKE ? OR co.name LIKE ? OR tc.code LIKE ?)",k,k,k,k);} if(status!=null&&!status.isBlank())q.and("sc.status = ?",status); if(mark!=null&&!mark.isBlank())q.and("sc.mark = ?",mark); if(minTotal!=null)q.and("sc.total_score >= ?",minTotal); if(maxTotal!=null)q.and("sc.total_score <= ?",maxTotal);
        String col=switch(sortBy==null?"":sortBy){case "studentNo"->"st.student_no";case "totalScore"->"sc.total_score";case "courseName"->"co.name";case "semesterId"->"se.id";case "updatedAt"->"sc.updated_at";default->"sc.id";}; q.order(col+("asc".equalsIgnoreCase(sortDir)?" ASC":" DESC")); return q;
    }
    private QuerySpec reviewQuery(){ return QuerySpec.of("tc.id,tc.code,tc.course_id AS courseId,c.name AS courseName,tc.teacher_id AS teacherId,t.name AS teacherName,tc.semester_id AS semesterId,s.name AS semesterName,tc.status,(SELECT COUNT(*) FROM score sc WHERE sc.teaching_class_id=tc.id) AS scoreCount,(SELECT COUNT(*) FROM score sc WHERE sc.teaching_class_id=tc.id AND sc.status='SUBMITTED') AS submittedCount,(SELECT MIN(sc.submitted_at) FROM score sc WHERE sc.teaching_class_id=tc.id AND sc.status='SUBMITTED') AS submittedAt","teaching_class tc JOIN course c ON c.id=tc.course_id JOIN teacher t ON t.id=tc.teacher_id JOIN semester s ON s.id=tc.semester_id").and("EXISTS (SELECT 1 FROM score sc WHERE sc.teaching_class_id=tc.id AND sc.status='SUBMITTED')"); }
    private Map<String,Object> decorate(Map<String,Object> row){ Map<String,Object> r=new LinkedHashMap<>(row); BigDecimal total=dec(r.get("totalScore")); r.put("gradePoint",GradeCalculator.gradePoint(total)); r.put("passed",total==null?null:total.compareTo(new BigDecimal("60"))>=0&&!Set.of("ABSENT","CHEAT").contains(String.valueOf(r.get("mark")))); return r; }
    private Map<String,Object> requireOwnTeacher(LoginUser user,long tcId){
        if(!"TEACHER".equals(user.userType()))throw BusinessException.forbidden("仅授课教师可执行成绩录入"); Long tid=custom.findTeacherIdByUser(user.id()); if(tid==null||custom.countTeachingClasses(tid,null,null,null)==0)throw BusinessException.forbidden("教师档案未绑定"); Map<String,Object> tc=custom.findTeachingClassDetail(tcId); if(tc==null)throw BusinessException.notFound("教学班不存在"); if(((Number)tc.get("teacherId")).longValue()!=tid)throw BusinessException.forbidden("只能操作本人教学班"); return tc;
    }
    private void requireReviewer(LoginUser user){ if(!"ADMIN".equals(user.userType())||!user.has("score:review:action"))throw BusinessException.forbidden("仅教务管理员可审核成绩"); }
    private BigDecimal draftTotal(BigDecimal u,BigDecimal m,BigDecimal f,BigDecimal ur,BigDecimal mr,BigDecimal fr,String mark){ GradeCalculator.validateRange(u,"平时成绩");GradeCalculator.validateRange(m,"期中成绩");GradeCalculator.validateRange(f,"期末成绩"); if("ABSENT".equals(mark)||"CHEAT".equals(mark))return ZERO; if("DEFERRED".equals(mark))return null; if(u==null)return null; if(mr.signum()>0&&m==null)return null; if(f==null)return null; return u.multiply(ur).add((m==null?BigDecimal.ZERO:m).multiply(mr)).add(f.multiply(fr)).divide(new BigDecimal("100"),2,RoundingMode.HALF_UP); }
    private void audit(Long scoreId,Long tcId,Long studentId,String action,String before,String after,String reason,LoginUser user,LocalDateTime ignored){ Map<String,Object> v=new LinkedHashMap<>();v.put("score_id",scoreId);v.put("teaching_class_id",tcId);v.put("student_id",studentId);v.put("action",action);v.put("before_value",before);v.put("after_value",after);v.put("reason",reason);v.put("operator_id",user.id());v.put("operator_name",user.realName());mapper.insert("score_audit_log",v); }
    private static BigDecimal dec(Object v){ if(v==null)return null;if(v instanceof BigDecimal b)return b;return new BigDecimal(String.valueOf(v)); }
    private boolean equalsScore(BigDecimal a,BigDecimal b){if(a==null||b==null)return a==b;return a.compareTo(b)==0;}
}