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

import java.util.Map;

@RestController
@RequestMapping("/api/base")
@RequiredArgsConstructor
public class BaseDataController {
    private final BaseDataService service;
    @GetMapping("/options") public ApiResponse<Map<String,Object>> options(){ CurrentUser.get(); return ApiResponse.ok(service.options()); }
    private void read(String p){ SystemService.require(CurrentUser.get(),p); } private void write(String p){ SystemService.require(CurrentUser.get(),p); }
    private <T> ApiResponse<PageResult<Map<String,Object>>> list(String type,int page,int size,String keyword,Long filterId){ return ApiResponse.ok(service.list(type,page,size,keyword,filterId)); }

    @GetMapping("/colleges") public ApiResponse<PageResult<Map<String,Object>>> colleges(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size,@RequestParam(required=false)String keyword){read("base:college:list");return list("colleges",page,size,keyword,null);}
    @PostMapping("/colleges") public ApiResponse<Map<String,Object>> addCollege(@Valid @RequestBody CollegeRequest r){write("base:college:manage");return ApiResponse.ok(service.create("colleges",r));}
    @PutMapping("/colleges/{id}") public ApiResponse<Void> editCollege(@PathVariable long id,@Valid @RequestBody CollegeRequest r){write("base:college:manage");service.update("colleges",id,r);return ApiResponse.ok();}
    @DeleteMapping("/colleges/{id}") public ApiResponse<Void> delCollege(@PathVariable long id){write("base:college:manage");service.delete("colleges",id);return ApiResponse.ok();}

    @GetMapping("/majors") public ApiResponse<PageResult<Map<String,Object>>> majors(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size,@RequestParam(required=false)String keyword,@RequestParam(required=false)Long collegeId){read("base:major:list");return list("majors",page,size,keyword,collegeId);}
    @PostMapping("/majors") public ApiResponse<Map<String,Object>> addMajor(@Valid @RequestBody MajorRequest r){write("base:major:manage");return ApiResponse.ok(service.create("majors",r));}
    @PutMapping("/majors/{id}") public ApiResponse<Void> editMajor(@PathVariable long id,@Valid @RequestBody MajorRequest r){write("base:major:manage");service.update("majors",id,r);return ApiResponse.ok();}
    @DeleteMapping("/majors/{id}") public ApiResponse<Void> delMajor(@PathVariable long id){write("base:major:manage");service.delete("majors",id);return ApiResponse.ok();}

    @GetMapping("/classes") public ApiResponse<PageResult<Map<String,Object>>> classes(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size,@RequestParam(required=false)String keyword,@RequestParam(required=false)Long majorId){read("base:class:list");return list("classes",page,size,keyword,majorId);}
    @PostMapping("/classes") public ApiResponse<Map<String,Object>> addClass(@Valid @RequestBody ClassRequest r){write("base:class:manage");return ApiResponse.ok(service.create("classes",r));}
    @PutMapping("/classes/{id}") public ApiResponse<Void> editClass(@PathVariable long id,@Valid @RequestBody ClassRequest r){write("base:class:manage");service.update("classes",id,r);return ApiResponse.ok();}
    @DeleteMapping("/classes/{id}") public ApiResponse<Void> delClass(@PathVariable long id){write("base:class:manage");service.delete("classes",id);return ApiResponse.ok();}

    @GetMapping("/students") public ApiResponse<PageResult<Map<String,Object>>> students(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size,@RequestParam(required=false)String keyword,@RequestParam(required=false)Long classId){read("base:student:list");return list("students",page,size,keyword,classId);}
    @PostMapping("/students") public ApiResponse<Map<String,Object>> addStudent(@Valid @RequestBody StudentRequest r){write("base:student:manage");return ApiResponse.ok(service.create("students",r));}
    @PutMapping("/students/{id}") public ApiResponse<Void> editStudent(@PathVariable long id,@Valid @RequestBody StudentRequest r){write("base:student:manage");service.update("students",id,r);return ApiResponse.ok();}
    @DeleteMapping("/students/{id}") public ApiResponse<Void> delStudent(@PathVariable long id){write("base:student:manage");service.delete("students",id);return ApiResponse.ok();}

    @GetMapping("/teachers") public ApiResponse<PageResult<Map<String,Object>>> teachers(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size,@RequestParam(required=false)String keyword,@RequestParam(required=false)Long collegeId){read("base:teacher:list");return list("teachers",page,size,keyword,collegeId);}
    @PostMapping("/teachers") public ApiResponse<Map<String,Object>> addTeacher(@Valid @RequestBody TeacherRequest r){write("base:teacher:manage");return ApiResponse.ok(service.create("teachers",r));}
    @PutMapping("/teachers/{id}") public ApiResponse<Void> editTeacher(@PathVariable long id,@Valid @RequestBody TeacherRequest r){write("base:teacher:manage");service.update("teachers",id,r);return ApiResponse.ok();}
    @DeleteMapping("/teachers/{id}") public ApiResponse<Void> delTeacher(@PathVariable long id){write("base:teacher:manage");service.delete("teachers",id);return ApiResponse.ok();}

    @GetMapping("/courses") public ApiResponse<PageResult<Map<String,Object>>> courses(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size,@RequestParam(required=false)String keyword,@RequestParam(required=false)Long collegeId){read("base:course:list");return list("courses",page,size,keyword,collegeId);}
    @PostMapping("/courses") public ApiResponse<Map<String,Object>> addCourse(@Valid @RequestBody CourseRequest r){write("base:course:manage");return ApiResponse.ok(service.create("courses",r));}
    @PutMapping("/courses/{id}") public ApiResponse<Void> editCourse(@PathVariable long id,@Valid @RequestBody CourseRequest r){write("base:course:manage");service.update("courses",id,r);return ApiResponse.ok();}
    @DeleteMapping("/courses/{id}") public ApiResponse<Void> delCourse(@PathVariable long id){write("base:course:manage");service.delete("courses",id);return ApiResponse.ok();}

    @GetMapping("/semesters") public ApiResponse<PageResult<Map<String,Object>>> semesters(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size,@RequestParam(required=false)String keyword){read("base:semester:list");return list("semesters",page,size,keyword,null);}
    @PostMapping("/semesters") public ApiResponse<Map<String,Object>> addSemester(@Valid @RequestBody SemesterRequest r){write("base:semester:manage");return ApiResponse.ok(service.create("semesters",r));}
    @PutMapping("/semesters/{id}") public ApiResponse<Void> editSemester(@PathVariable long id,@Valid @RequestBody SemesterRequest r){write("base:semester:manage");service.update("semesters",id,r);return ApiResponse.ok();}
    @DeleteMapping("/semesters/{id}") public ApiResponse<Void> delSemester(@PathVariable long id){write("base:semester:manage");service.delete("semesters",id);return ApiResponse.ok();}
}