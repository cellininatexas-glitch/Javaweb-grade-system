package com.gradesystem.grade.controller;

import com.gradesystem.grade.common.ApiResponse;
import com.gradesystem.grade.common.BusinessException;
import com.gradesystem.grade.common.PageResult;
import com.gradesystem.grade.dto.ScoreDtos.*;
import com.gradesystem.grade.security.CurrentUser;
import com.gradesystem.grade.security.LoginUser;
import com.gradesystem.grade.service.ExcelExportService;
import com.gradesystem.grade.service.ScoreService;
import com.gradesystem.grade.service.SystemService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import org.springframework.security.access.prepost.PreAuthorize;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/scores")
@RequiredArgsConstructor
public class ScoreController {
    private final ScoreService service; private final ExcelExportService excel;
    @PreAuthorize("hasAuthority('score:query')")
    @GetMapping public ApiResponse<PageResult<Map<String,Object>>> search(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size,@RequestParam(required=false)Long semesterId,@RequestParam(required=false)Long teachingClassId,@RequestParam(required=false)String keyword,@RequestParam(required=false)String status,@RequestParam(required=false)String mark,@RequestParam(required=false)BigDecimal minTotal,@RequestParam(required=false)BigDecimal maxTotal,@RequestParam(required=false)String sortBy,@RequestParam(required=false)String sortDir){ return ApiResponse.ok(service.search(CurrentUser.get(),page,size,semesterId,teachingClassId,keyword,status,mark,minTotal,maxTotal,sortBy,sortDir)); }
    @PreAuthorize("hasAuthority('score:query')")
    @GetMapping("/my") public ApiResponse<PageResult<Map<String,Object>>> my(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="20")int size,@RequestParam(required=false)Long semesterId,@RequestParam(required=false)String keyword){ LoginUser u=CurrentUser.get(); if(!"STUDENT".equals(u.userType()))throw BusinessException.forbidden("仅学生可查看本人成绩"); return ApiResponse.ok(service.search(u,page,size,semesterId,null,keyword,"APPROVED",null,null,null,"id","desc")); }
    @PreAuthorize("hasAuthority('score:query')")
    @GetMapping("/my/summary") public ApiResponse<Map<String,Object>> mySummary(@RequestParam(required=false)Long semesterId){ return ApiResponse.ok(service.mySummary(CurrentUser.get(),semesterId)); }
    @PreAuthorize("hasAuthority('score:entry')")
    @GetMapping("/entry/{tcId}") public ApiResponse<Map<String,Object>> entry(@PathVariable long tcId){ return ApiResponse.ok(service.entry(CurrentUser.get(),tcId)); }
    @PreAuthorize("hasAuthority('score:save')")
    @PutMapping("/entry/{tcId}") public ApiResponse<Map<String,Object>> save(@PathVariable long tcId,@Valid @RequestBody ScoreBatch batch){ return ApiResponse.ok(service.save(CurrentUser.get(),tcId,batch)); }
    @PreAuthorize("hasAuthority('score:submit')")
    @PostMapping("/entry/{tcId}/submit") public ApiResponse<Map<String,Object>> submit(@PathVariable long tcId){ return ApiResponse.ok(service.submit(CurrentUser.get(),tcId)); }
    @PreAuthorize("hasAuthority('score:review')")
    @GetMapping("/review/pending") public ApiResponse<PageResult<Map<String,Object>>> pending(@RequestParam(defaultValue="1")int page,@RequestParam(defaultValue="10")int size){ SystemService.require(CurrentUser.get(),"score:review"); return ApiResponse.ok(service.reviewPending(page,size)); }
    @PreAuthorize("hasAuthority('score:review:action')")
    @PostMapping("/review/{tcId}/approve") public ApiResponse<Void> approve(@PathVariable long tcId,@RequestBody(required=false) ApproveRequest req){ service.approve(CurrentUser.get(),tcId,req==null?null:req.comment()); return ApiResponse.ok(); }
    @PreAuthorize("hasAuthority('score:review:action')")
    @PostMapping("/review/{tcId}/reject") public ApiResponse<Void> reject(@PathVariable long tcId,@Valid @RequestBody RejectRequest req){ service.reject(CurrentUser.get(),tcId,req.reason()); return ApiResponse.ok(); }
    @PreAuthorize("hasAuthority('score:export')")
    @GetMapping("/export") public void export(@RequestParam(required=false)Long semesterId,@RequestParam(required=false)Long teachingClassId,@RequestParam(required=false)String keyword,@RequestParam(required=false)String status,@RequestParam(required=false)String mark,@RequestParam(required=false)BigDecimal minTotal,@RequestParam(required=false)BigDecimal maxTotal,HttpServletResponse res) throws IOException { LoginUser u=CurrentUser.get(); List<Map<String,Object>> rows=service.searchAll(u,semesterId,teachingClassId,keyword,status,mark,minTotal,maxTotal); writeXlsx(res,rows,"成绩明细"); }
    @PreAuthorize("hasAuthority('score:export')")
    @GetMapping("/my/export") public void myExport(@RequestParam(required=false)Long semesterId,HttpServletResponse res) throws IOException { LoginUser u=CurrentUser.get(); if(!"STUDENT".equals(u.userType()))throw BusinessException.forbidden("仅学生可导出本人成绩单"); List<Map<String,Object>> rows=service.searchAll(u,semesterId,null,null,"APPROVED",null,null,null); writeXlsx(res,rows,"个人成绩单"); }
    @PreAuthorize("hasAuthority('score:query')")
    @GetMapping("/{id}") public ApiResponse<Map<String,Object>> get(@PathVariable long id){ return ApiResponse.ok(service.get(CurrentUser.get(),id)); }
    private void writeXlsx(HttpServletResponse res,List<Map<String,Object>> rows,String prefix) throws IOException { String filename=prefix+"_"+LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))+".xlsx"; res.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");res.setHeader("Content-Disposition","attachment; filename*=UTF-8''"+URLEncoder.encode(filename,StandardCharsets.UTF_8).replace("+","%20")); excel.exportScores(res.getOutputStream(),rows); }
}