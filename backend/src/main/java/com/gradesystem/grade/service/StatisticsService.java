package com.gradesystem.grade.service;

import com.gradesystem.grade.common.BusinessException;
import com.gradesystem.grade.mapper.CustomSqlMapper;
import com.gradesystem.grade.mapper.StatsMapper;
import com.gradesystem.grade.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
@RequiredArgsConstructor
public class StatisticsService {
    private final StatsMapper stats; private final CustomSqlMapper custom;
    public Map<String,Object> overview(LoginUser u){
        Map<String,Object> raw; if("ADMIN".equals(u.userType()))raw=new LinkedHashMap<>(stats.adminOverview()); else if("TEACHER".equals(u.userType())){Long tid=requireTeacherId(u);raw=new LinkedHashMap<>(stats.teacherOverview(tid));}else{Long sid=requireStudentId(u);raw=new LinkedHashMap<>(stats.studentOverview(sid));long n=num(raw.get("countForPass"));raw.put("passRate",n==0?0.0:round(num(raw.get("passCount"))*100.0/n,1));}
        raw.put("role",u.userType()); return raw;
    }
    public Map<String,Object> analysis(LoginUser u,Long semesterId,Long courseId,Long tcId){
        Scope s=scope(u); List<Map<String,Object>> rows=stats.approvedRows(semesterId,courseId,s.teacherId,tcId,s.studentId);
        int[] bins=new int[5]; int normal=0,absent=0,deferred=0,cheat=0; BigDecimal sum=BigDecimal.ZERO; int counted=0,passed=0; BigDecimal max=null,min=null;
        for(Map<String,Object> r:rows){String mark=String.valueOf(r.get("mark"));switch(mark){case "NORMAL"->normal++;case "ABSENT"->absent++;case "DEFERRED"->deferred++;case "CHEAT"->cheat++;default->{}} BigDecimal t=dec(r.get("totalScore")); if(t==null)continue; counted++;sum=sum.add(t);if(max==null||t.compareTo(max)>0)max=t;if(min==null||t.compareTo(min)<0)min=t;if("NORMAL".equals(mark)&&t.compareTo(new BigDecimal("60"))>=0)passed++; bins[bin(t)]++;}
        Map<String,Object> out=new LinkedHashMap<>();out.put("studentCount",rows.size());out.put("counted",counted);out.put("average",counted==0?0:sum.divide(BigDecimal.valueOf(counted),2,RoundingMode.HALF_UP));out.put("max",max==null?0:max);out.put("min",min==null?0:min);out.put("passCount",passed);out.put("passRate",counted==0?0:round(passed*100.0/counted,1));
        List<Map<String,Object>> b=new ArrayList<>(); String[] labels={"不及格（<60）","及格（60–69）","中等（70–79）","良好（80–89）","优秀（90–100）"};for(int i=0;i<5;i++)b.add(Map.of("label",labels[i],"count",bins[i]));out.put("bins",b);
        List<Map<String,Object>> marks=new ArrayList<>();marks.add(Map.of("name","正常","value",normal));marks.add(Map.of("name","缺考","value",absent));marks.add(Map.of("name","缓考","value",deferred));marks.add(Map.of("name","作弊","value",cheat));out.put("marks",marks);
        return out;
    }
    public List<Map<String,Object>> ranking(LoginUser u,Long semesterId,Long courseId){ Scope s=scope(u); List<Map<String,Object>> rows=stats.approvedRows(semesterId,courseId,s.teacherId,null,s.studentId); Map<Long,List<Map<String,Object>>> groups=new LinkedHashMap<>();for(Map<String,Object>r:rows){groups.computeIfAbsent(((Number)r.get("teachingClassId")).longValue(),k->new ArrayList<>()).add(r);} List<Map<String,Object>> out=new ArrayList<>();for(List<Map<String,Object>> g:groups.values()){Map<String,Object> f=g.get(0);BigDecimal sum=BigDecimal.ZERO,max=null,min=null;int counted=0,pass=0;for(Map<String,Object>r:g){BigDecimal t=dec(r.get("totalScore"));if(t==null)continue;counted++;sum=sum.add(t);if(max==null||t.compareTo(max)>0)max=t;if(min==null||t.compareTo(min)<0)min=t;if("NORMAL".equals(String.valueOf(r.get("mark")))&&t.compareTo(new BigDecimal("60"))>=0)pass++;}Map<String,Object> row=new LinkedHashMap<>();row.put("semesterId",f.get("semesterId"));row.put("semesterName",f.get("semesterName"));row.put("teachingClassId",f.get("teachingClassId"));row.put("teachingClassCode",f.get("teachingClassCode"));row.put("courseCode",f.get("courseCode"));row.put("courseName",f.get("courseName"));row.put("teacherName",f.get("teacherName"));row.put("studentCount",counted);row.put("avgScore",counted==0?0:sum.divide(BigDecimal.valueOf(counted),2,RoundingMode.HALF_UP));row.put("maxScore",max==null?0:max);row.put("minScore",min==null?0:min);row.put("passCount",pass);row.put("passRate",counted==0?0:round(pass*100.0/counted,1));out.add(row);}out.sort((a,b)->dec(b.get("avgScore")).compareTo(dec(a.get("avgScore"))));return out; }
    public List<Map<String,Object>> trend(LoginUser u){Scope s=scope(u);return stats.trend(s.teacherId,s.studentId);}
    private Scope scope(LoginUser u){if("ADMIN".equals(u.userType()))return new Scope(null,null);if("TEACHER".equals(u.userType()))return new Scope(requireTeacherId(u),null);return new Scope(null,requireStudentId(u));}
    private Long requireTeacherId(LoginUser u){Long id=custom.findTeacherIdByUser(u.id());if(id==null)throw BusinessException.forbidden("教师档案未绑定");return id;}private Long requireStudentId(LoginUser u){Long id=custom.findStudentIdByUser(u.id());if(id==null)throw BusinessException.forbidden("学生档案未绑定");return id;}
    private int bin(BigDecimal t){if(t.compareTo(new BigDecimal("60"))<0)return 0;if(t.compareTo(new BigDecimal("70"))<0)return 1;if(t.compareTo(new BigDecimal("80"))<0)return 2;if(t.compareTo(new BigDecimal("90"))<0)return 3;return 4;}
    private static long num(Object v){return v==null?0:((Number)v).longValue();}private static BigDecimal dec(Object v){return v==null?null:v instanceof BigDecimal b?b:new BigDecimal(String.valueOf(v));}private static double round(double v,int scale){return BigDecimal.valueOf(v).setScale(scale,RoundingMode.HALF_UP).doubleValue();}private record Scope(Long teacherId,Long studentId){}
}