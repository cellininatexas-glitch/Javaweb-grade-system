package com.gradesystem.grade.controller;

import com.gradesystem.grade.common.ApiResponse;
import com.gradesystem.grade.common.PageResult;
import com.gradesystem.grade.dto.SystemDtos.*;
import com.gradesystem.grade.security.CurrentUser;
import com.gradesystem.grade.service.SystemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/system")
@RequiredArgsConstructor
public class SystemController {
    private final SystemService service;
    @GetMapping("/users") public ApiResponse<PageResult<Map<String,Object>>> users(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int size,@RequestParam(required=false) String keyword,@RequestParam(required=false) String userType,@RequestParam(required=false) Integer status){ SystemService.require(CurrentUser.get(),"system:user:list"); return ApiResponse.ok(service.users(page,size,keyword,userType,status)); }
    @PostMapping("/users") public ApiResponse<Map<String,Object>> createUser(@Valid @RequestBody UserRequest req){ SystemService.require(CurrentUser.get(),"system:user:manage"); return ApiResponse.ok(service.createUser(req)); }
    @PutMapping("/users/{id}") public ApiResponse<Void> updateUser(@PathVariable long id,@Valid @RequestBody UserRequest req){ SystemService.require(CurrentUser.get(),"system:user:manage"); service.updateUser(id,req); return ApiResponse.ok(); }
    @PutMapping("/users/{id}/status") public ApiResponse<Void> status(@PathVariable long id,@Valid @RequestBody StatusRequest req){ SystemService.require(CurrentUser.get(),"system:user:manage"); service.setStatus(CurrentUser.get(),id,req.status()); return ApiResponse.ok(); }
    @PutMapping("/users/{id}/reset-password") public ApiResponse<Map<String,Object>> reset(@PathVariable long id){ SystemService.require(CurrentUser.get(),"system:user:manage"); return ApiResponse.ok(service.resetPassword(CurrentUser.get(),id)); }
    @GetMapping("/roles") public ApiResponse<List<Map<String,Object>>> roles(){ SystemService.require(CurrentUser.get(),"system:role:list"); return ApiResponse.ok(service.roles()); }
    @GetMapping("/roles/{id}/permissions") public ApiResponse<List<Long>> rolePerms(@PathVariable long id){ SystemService.require(CurrentUser.get(),"system:role:list"); return ApiResponse.ok(service.rolePermissions(id)); }
    @PutMapping("/roles/{id}/permissions") public ApiResponse<Void> updateRolePerms(@PathVariable long id,@Valid @RequestBody RolePermissionsRequest req){ SystemService.require(CurrentUser.get(),"system:role:manage"); service.updateRolePermissions(id,req.permissionIds()); return ApiResponse.ok(); }
    @GetMapping("/permissions/tree") public ApiResponse<List<Map<String,Object>>> permTree(){ SystemService.require(CurrentUser.get(),"system:role:list"); return ApiResponse.ok(service.permissionTree()); }
}