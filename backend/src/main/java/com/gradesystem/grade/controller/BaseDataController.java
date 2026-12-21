package com.gradesystem.grade.controller;

import com.gradesystem.grade.common.ApiResponse;
import com.gradesystem.grade.common.PageResult;
import com.gradesystem.grade.dto.BaseDtos.*;
import com.gradesystem.grade.security.CurrentUser;
import com.gradesystem.grade.service.BaseDataService;
import com.gradesystem.grade.service.SystemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import org.springframework.security.access.prepost.PreAuthorize;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/base")
@RequiredArgsConstructor
public class BaseDataController {
    private final BaseDataService service;
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/options") public ApiResponse<Map<String,Object>> options(){ CurrentUser.get(); return ApiResponse.ok(service.options()); }
    private void read(String p){ SystemService.require(CurrentUser.get(),p); } private void write(String p){ SystemService.require(CurrentUser.get(),p); }
    private <T> ApiResponse<PageResult<Map<String,Object>>> list(String type,int page,int size,String keyword,Long filterId){ return ApiResponse.ok(service.list(type,page,size,keyword,filterId)); }

    @PreAuthorize("hasAuthority('base:college:list')")
    @GetMapping("/colleges") public ApiResponse<PageResult<Map<String,Object>>> colleges(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size,@RequestParam(required=false)String keyword){read("base:college:list");return list("colleges",page,size,keyword,null);}
    @PreAuthorize("hasAuthority('base:college:manage')")
    @PostMapping("/colleges") public ApiResponse<Map<String,Object>> addCollege(@Valid @RequestBody CollegeRequest r){write("base:college:manage");return ApiResponse.ok(service.create("colleges",r));}
    @PreAuthorize("hasAuthority('base:college:manage')")
    @PutMapping("/colleges/{id}") public ApiResponse<Void> editCollege(@PathVariable long id,@Valid @RequestBody CollegeRequest r){write("base:college:manage");service.update("colleges",id,r);return ApiResponse.ok();}
    @PreAuthorize("hasAuthority('base:college:manage')")
    @DeleteMapping("/colleges/{id}") public ApiResponse<Void> delCollege(@PathVariable long id){write("base:college:manage");service.delete("colleges",id);return ApiResponse.ok();}

    @PreAuthorize("hasAuthority('base:major:list')")
    @GetMapping("/majors") public ApiResponse<PageResult<Map<String,Object>>> majors(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size,@RequestParam(required=false)String keyword,@RequestParam(required=false)Long collegeId){read("base:major:list");return list("majors",page,size,keyword,collegeId);}
    @PreAuthorize("hasAuthority('base:major:manage')")
    @PostMapping("/majors") public ApiResponse<Map<String,Object>> addMajor(@Valid @RequestBody MajorRequest r){write("base:major:manage");return ApiResponse.ok(service.create("majors",r));}
    @PreAuthorize("hasAuthority('base:major:manage')")
    @PutMapping("/majors/{id}") public ApiResponse<Void> editMajor(@PathVariable long id,@Valid @RequestBody MajorRequest r){write("base:major:manage");service.update("majors",id,r);return ApiResponse.ok();}
    @PreAuthorize("hasAuthority('base:major:manage')")
    @DeleteMapping("/majors/{id}") public ApiResponse<Void> delMajor(@PathVariable long id){write("base:major:manage");service.delete("majors",id);return ApiResponse.ok();}

    @PreAuthorize("hasAuthority('base:class:list')")
    @GetMapping("/classes") public ApiResponse<PageResult<Map<String,Object>>> classes(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size,@RequestParam(required=false)String keyword,@RequestParam(required=false)Long majorId){read("base:class:list");return list("classes",page,size,keyword,majorId);}
    @PreAuthorize("hasAuthority('base:class:manage')")
    @PostMapping("/classes") public ApiResponse<Map<String,Object>> addClass(@Valid @RequestBody ClassRequest r){write("base:class:manage");return ApiResponse.ok(service.create("classes",r));}
    @PreAuthorize("hasAuthority('base:class:manage')")
    @PutMapping("/classes/{id}") public ApiResponse<Void> editClass(@PathVariable long id,@Valid @RequestBody ClassRequest r){write("base:class:manage");service.update("classes",id,r);return ApiResponse.ok();}
    @PreAuthorize("hasAuthority('base:class:manage')")
    @DeleteMapping("/classes/{id}") public ApiResponse<Void> delClass(@PathVariable long id){write("base:class:manage");service.delete("classes",id);return ApiResponse.ok();}

    @PreAuthorize("hasAuthority('base:student:list')")
    @GetMapping("/students") public ApiResponse<PageResult<Map<String,Object>>> students(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size,@RequestParam(required=false)String keyword,@RequestParam(required=false)Long classId){read("base:student:list");return list("students",page,size,keyword,classId);}
    @PreAuthorize("hasAuthority('base:student:manage')")
    @PostMapping("/students") public ApiResponse<Map<String,Object>> addStudent(@Valid @RequestBody StudentRequest r){write("base:student:manage");return ApiResponse.ok(service.create("students",r));}
    @PreAuthorize("hasAuthority('base:student:manage')")
    @PutMapping("/students/{id}") public ApiResponse<Void> editStudent(@PathVariable long id,@Valid @RequestBody StudentRequest r){write("base:student:manage");service.update("students",id,r);return ApiResponse.ok();}
    @PreAuthorize("hasAuthority('base:student:manage')")
    @DeleteMapping("/students/{id}") public ApiResponse<Void> delStudent(@PathVariable long id){write("base:student:manage");service.delete("students",id);return ApiResponse.ok();}

    @PreAuthorize("hasAuthority('base:teacher:list')")
    @GetMapping("/teachers") public ApiResponse<PageResult<Map<String,Object>>> teachers(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size,@RequestParam(required=false)String keyword,@RequestParam(required=false)Long collegeId){read("base:teacher:list");return list("teachers",page,size,keyword,collegeId);}
    @PreAuthorize("hasAuthority('base:teacher:manage')")
    @PostMapping("/teachers") public ApiResponse<Map<String,Object>> addTeacher(@Valid @RequestBody TeacherRequest r){write("base:teacher:manage");return ApiResponse.ok(service.create("teachers",r));}
    @PreAuthorize("hasAuthority('base:teacher:manage')")
    @PutMapping("/teachers/{id}") public ApiResponse<Void> editTeacher(@PathVariable long id,@Valid @RequestBody TeacherRequest r){write("base:teacher:manage");service.update("teachers",id,r);return ApiResponse.ok();}
    @PreAuthorize("hasAuthority('base:teacher:manage')")
    @DeleteMapping("/teachers/{id}") public ApiResponse<Void> delTeacher(@PathVariable long id){write("base:teacher:manage");service.delete("teachers",id);return ApiResponse.ok();}

    @PreAuthorize("hasAuthority('base:course:list')")
    @GetMapping("/courses") public ApiResponse<PageResult<Map<String,Object>>> courses(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size,@RequestParam(required=false)String keyword,@RequestParam(required=false)Long collegeId){read("base:course:list");return list("courses",page,size,keyword,collegeId);}
    @PreAuthorize("hasAuthority('base:course:manage')")
    @PostMapping("/courses") public ApiResponse<Map<String,Object>> addCourse(@Valid @RequestBody CourseRequest r){write("base:course:manage");return ApiResponse.ok(service.create("courses",r));}
    @PreAuthorize("hasAuthority('base:course:manage')")
    @PutMapping("/courses/{id}") public ApiResponse<Void> editCourse(@PathVariable long id,@Valid @RequestBody CourseRequest r){write("base:course:manage");service.update("courses",id,r);return ApiResponse.ok();}
    @PreAuthorize("hasAuthority('base:course:manage')")
    @DeleteMapping("/courses/{id}") public ApiResponse<Void> delCourse(@PathVariable long id){write("base:course:manage");service.delete("courses",id);return ApiResponse.ok();}

    @PreAuthorize("hasAuthority('base:semester:list')")
    @GetMapping("/semesters") public ApiResponse<PageResult<Map<String,Object>>> semesters(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size,@RequestParam(required=false)String keyword){read("base:semester:list");return list("semesters",page,size,keyword,null);}
    @PreAuthorize("hasAuthority('base:semester:manage')")
    @PostMapping("/semesters") public ApiResponse<Map<String,Object>> addSemester(@Valid @RequestBody SemesterRequest r){write("base:semester:manage");return ApiResponse.ok(service.create("semesters",r));}
    @PreAuthorize("hasAuthority('base:semester:manage')")
    @PutMapping("/semesters/{id}") public ApiResponse<Void> editSemester(@PathVariable long id,@Valid @RequestBody SemesterRequest r){write("base:semester:manage");service.update("semesters",id,r);return ApiResponse.ok();}
    @PreAuthorize("hasAuthority('base:semester:manage')")
    @DeleteMapping("/semesters/{id}") public ApiResponse<Void> delSemester(@PathVariable long id){write("base:semester:manage");service.delete("semesters",id);return ApiResponse.ok();}
}