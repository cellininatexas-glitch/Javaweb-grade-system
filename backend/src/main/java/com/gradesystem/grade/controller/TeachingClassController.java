package com.gradesystem.grade.controller;

import com.gradesystem.grade.common.ApiResponse;
import com.gradesystem.grade.common.PageResult;
import com.gradesystem.grade.dto.TeachingDtos.*;
import com.gradesystem.grade.security.CurrentUser;
import com.gradesystem.grade.service.TeachingClassService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/teaching-classes")
@RequiredArgsConstructor
public class TeachingClassController {
    private final TeachingClassService service;
    @GetMapping public ApiResponse<PageResult<Map<String,Object>>> list(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size,@RequestParam(required=false)Long semesterId,@RequestParam(required=false)String status,@RequestParam(required=false)String keyword){ return ApiResponse.ok(service.list(CurrentUser.get(),page,size,semesterId,status,keyword)); }
    @GetMapping("/{id}") public ApiResponse<Map<String,Object>> detail(@PathVariable long id){ return ApiResponse.ok(service.detail(CurrentUser.get(),id)); }
    @PostMapping public ApiResponse<Map<String,Object>> create(@Valid @RequestBody TeachingClassRequest r){ return ApiResponse.ok(service.create(CurrentUser.get(),r)); }
    @PutMapping("/{id}") public ApiResponse<Void> update(@PathVariable long id,@Valid @RequestBody TeachingClassRequest r){ service.update(CurrentUser.get(),id,r); return ApiResponse.ok(); }
    @PostMapping("/{id}/publish") public ApiResponse<Map<String,Object>> publish(@PathVariable long id){ return ApiResponse.ok(service.publish(CurrentUser.get(),id)); }
    @DeleteMapping("/{id}") public ApiResponse<Void> delete(@PathVariable long id){ service.delete(CurrentUser.get(),id); return ApiResponse.ok(); }
    @PostMapping("/{id}/roster") public ApiResponse<Void> addStudent(@PathVariable long id,@Valid @RequestBody RosterAddRequest r){ service.addRosterStudent(CurrentUser.get(),id,r.studentId()); return ApiResponse.ok(); }
    @DeleteMapping("/{id}/roster/{studentId}") public ApiResponse<Void> removeStudent(@PathVariable long id,@PathVariable long studentId){ service.removeRosterStudent(CurrentUser.get(),id,studentId); return ApiResponse.ok(); }
}