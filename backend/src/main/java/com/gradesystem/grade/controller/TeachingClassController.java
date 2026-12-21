package com.gradesystem.grade.controller;

import com.gradesystem.grade.common.ApiResponse;
import com.gradesystem.grade.common.PageResult;
import com.gradesystem.grade.dto.TeachingDtos.*;
import com.gradesystem.grade.security.CurrentUser;
import com.gradesystem.grade.service.TeachingClassService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import org.springframework.security.access.prepost.PreAuthorize;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/teaching-classes")
@RequiredArgsConstructor
public class TeachingClassController {
    private final TeachingClassService service;
    @PreAuthorize("hasAuthority('teaching:class:list')")
    @GetMapping public ApiResponse<PageResult<Map<String,Object>>> list(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size,@RequestParam(required=false)Long semesterId,@RequestParam(required=false)String status,@RequestParam(required=false)String keyword){ return ApiResponse.ok(service.list(CurrentUser.get(),page,size,semesterId,status,keyword)); }
    @PreAuthorize("hasAuthority('teaching:class:list')")
    @GetMapping("/{id}") public ApiResponse<Map<String,Object>> detail(@PathVariable long id){ return ApiResponse.ok(service.detail(CurrentUser.get(),id)); }
    @PreAuthorize("hasAuthority('teaching:class:list')")
    @GetMapping("/{id}/roster") public ApiResponse<Map<String,Object>> roster(@PathVariable long id){ return ApiResponse.ok(service.roster(CurrentUser.get(),id)); }
    @PreAuthorize("hasAuthority('teaching:class:manage')")
    @PostMapping public ApiResponse<Map<String,Object>> create(@Valid @RequestBody TeachingClassRequest r){ return ApiResponse.ok(service.create(CurrentUser.get(),r)); }
    @PreAuthorize("hasAuthority('teaching:class:manage')")
    @PutMapping("/{id}") public ApiResponse<Void> update(@PathVariable long id,@Valid @RequestBody TeachingClassRequest r){ service.update(CurrentUser.get(),id,r); return ApiResponse.ok(); }
    @PreAuthorize("hasAuthority('teaching:class:manage')")
    @PostMapping("/{id}/publish") public ApiResponse<Map<String,Object>> publish(@PathVariable long id){ return ApiResponse.ok(service.publish(CurrentUser.get(),id)); }
    @PreAuthorize("hasAuthority('teaching:class:manage')")
    @PostMapping("/{id}/close") public ApiResponse<Map<String,Object>> close(@PathVariable long id){ return ApiResponse.ok(service.close(CurrentUser.get(),id)); }
    @PreAuthorize("hasAuthority('teaching:class:manage')")
    @DeleteMapping("/{id}") public ApiResponse<Void> delete(@PathVariable long id){ service.delete(CurrentUser.get(),id); return ApiResponse.ok(); }
    @PreAuthorize("hasAuthority('teaching:class:manage')")
    @PostMapping("/{id}/roster") public ApiResponse<Void> addStudent(@PathVariable long id,@Valid @RequestBody RosterAddRequest r){ service.addRosterStudent(CurrentUser.get(),id,r.studentId()); return ApiResponse.ok(); }
    @PreAuthorize("hasAuthority('teaching:class:manage')")
    @DeleteMapping("/{id}/roster/{studentId}") public ApiResponse<Void> removeStudent(@PathVariable long id,@PathVariable long studentId){ service.removeRosterStudent(CurrentUser.get(),id,studentId); return ApiResponse.ok(); }
}