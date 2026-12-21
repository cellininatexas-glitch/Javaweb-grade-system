package com.gradesystem.grade.service;

import com.gradesystem.grade.common.BusinessException;
import com.gradesystem.grade.common.PageResult;
import com.gradesystem.grade.dto.SystemDtos.*;
import com.gradesystem.grade.mapper.DynamicSqlMapper;
import com.gradesystem.grade.mapper.CustomSqlMapper;
import com.gradesystem.grade.mapper.QuerySpec;
import com.gradesystem.grade.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class SystemService {
    private final DynamicSqlMapper mapper; private final CustomSqlMapper customMapper; private final PasswordEncoder encoder;
    private static final String DEFAULT_PASSWORD = "Grade@123";

    public static void require(LoginUser user, String perm) { if (!user.has(perm) && !"ADMIN".equals(user.userType())) throw BusinessException.forbidden("无权执行该操作"); }

    public PageResult<Map<String,Object>> users(int page, int size, String keyword, String userType, Integer status) {
        QuerySpec q = QuerySpec.of("u.id,u.username,u.real_name AS realName,u.user_type AS userType,u.phone,u.email,u.status,u.last_login_at AS lastLoginAt,u.created_at AS createdAt,r.code AS roleCode,r.name AS roleName", "sys_user u JOIN sys_user_role ur ON ur.user_id=u.id JOIN sys_role r ON r.id=ur.role_id")
            .order("u.id ASC").page(page,size);
        if (keyword != null && !keyword.isBlank()) q.and("(u.username LIKE CONCAT('%',?,'%') OR u.real_name LIKE CONCAT('%',?,'%') OR u.phone LIKE CONCAT('%',?,'%'))", keyword.trim(),keyword.trim(),keyword.trim());
        if (userType != null && !userType.isBlank()) q.and("u.user_type = ?", userType);
        if (status != null) q.and("u.status = ?", status);
        return PageResult.of(mapper.selectList(q), mapper.count(q), q.page, q.size);
    }
    @Transactional public Map<String,Object> createUser(UserRequest req) {
        if (mapper.count(QuerySpec.of("*","sys_user").and("username = ?",req.username().trim())) > 0) throw BusinessException.conflict("账号已存在");
        Map<String,Object> v = new LinkedHashMap<>(); v.put("username",req.username().trim()); v.put("password",encoder.encode(DEFAULT_PASSWORD)); v.put("real_name",req.realName().trim()); v.put("user_type",req.userType()); v.put("phone",blank(req.phone())); v.put("email",blank(req.email())); v.put("status",req.status()==null?1:req.status());
        mapper.insert("sys_user",v); long id=mapper.lastInsertId();
        long roleId = mapper.count(QuerySpec.of("*","sys_role").and("code = ?",req.userType())) > 0 ? ((Number)mapper.selectList(QuerySpec.of("id","sys_role").and("code = ?",req.userType())).get(0).get("id")).longValue() : 1L;
        mapper.insert("sys_user_role",Map.of("user_id",id,"role_id",roleId));
        Map<String,Object> out=new LinkedHashMap<>(); out.put("id",id); out.put("initialPassword",DEFAULT_PASSWORD); return out;
    }
    public void updateUser(long id, UserRequest req) {
        Map<String,Object> old=mapper.findById("sys_user",id); if(old==null) throw BusinessException.notFound("用户不存在");
        QuerySpec dup=QuerySpec.of("id","sys_user").and("username = ?",req.username().trim()).and("id <> ?",id); if(mapper.count(dup)>0) throw BusinessException.conflict("账号已存在");
        if (id==1 && (!"admin".equals(req.username().trim()) || (req.status()!=null && req.status()==0))) throw new BusinessException("内置管理员账号不可改名或禁用");
        Map<String,Object> v=new LinkedHashMap<>(); v.put("username",req.username().trim()); v.put("real_name",req.realName().trim()); v.put("phone",blank(req.phone())); v.put("email",blank(req.email())); if(req.status()!=null) v.put("status",req.status()); mapper.updateById("sys_user",id,v);
    }
    public void setStatus(LoginUser op,long id,int status){ if(id==op.id() && status==0) throw new BusinessException("不能禁用当前登录账号"); if(mapper.findById("sys_user",id)==null) throw BusinessException.notFound("用户不存在"); if(id==1&&status==0)throw new BusinessException("内置管理员不可禁用"); mapper.updateById("sys_user",id,Map.of("status",status)); }
    public Map<String,Object> resetPassword(LoginUser op,long id){ if(id==op.id())throw new BusinessException("请在个人中心修改自己的密码"); if(mapper.findById("sys_user",id)==null)throw BusinessException.notFound("用户不存在"); mapper.updateById("sys_user",id,Map.of("password",encoder.encode(DEFAULT_PASSWORD))); return Map.of("initialPassword",DEFAULT_PASSWORD); }

    public List<Map<String,Object>> roles(){ return mapper.selectList(QuerySpec.of("r.id,r.code,r.name,r.description,(SELECT COUNT(*) FROM sys_user_role ur WHERE ur.role_id=r.id) AS userCount,(SELECT COUNT(*) FROM sys_role_permission rp WHERE rp.role_id=r.id) AS permissionCount","sys_role r").order("r.id")); }
    public List<Long> rolePermissions(long roleId){ return mapper.selectList(QuerySpec.of("permission_id AS permissionId","sys_role_permission").and("role_id = ?",roleId)).stream().map(m->((Number)m.get("permissionId")).longValue()).toList(); }
    @Transactional public void updateRolePermissions(long roleId, List<Long> ids){ if(roleId==1)throw new BusinessException("系统管理员角色默认拥有全部权限，不允许收窄"); if(mapper.findById("sys_role",roleId)==null)throw BusinessException.notFound("角色不存在"); for(Long pid:ids){ if(mapper.findById("sys_permission",pid)==null)throw new BusinessException("权限不存在: "+pid); } customMapper.deleteRolePermissions(roleId); for(Long pid:new LinkedHashSet<>(ids)){ mapper.insert("sys_role_permission",Map.of("role_id",roleId,"permission_id",pid)); } }
    public List<Map<String,Object>> permissionTree(){ List<Map<String,Object>> all=mapper.selectList(QuerySpec.of("id,code,name,type,parent_id AS parentId,path,icon,sort_no AS sortNo","sys_permission").order("sort_no,id")); List<Map<String,Object>> roots=new ArrayList<>(); for(Map<String,Object> p:all){ if(p.get("parentId")==null){ p.put("children",new ArrayList<Map<String,Object>>()); roots.add(p); } } for(Map<String,Object> p:all){ if(p.get("parentId")!=null){ long parent=((Number)p.get("parentId")).longValue(); roots.stream().filter(r->((Number)r.get("id")).longValue()==parent).findFirst().ifPresent(r->{ @SuppressWarnings("unchecked") List<Map<String,Object>> ch=(List<Map<String,Object>>)r.get("children"); ch.add(p); }); } } return roots; }
    private String blank(String s){ return s==null?"":s.trim(); }
}