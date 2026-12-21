package com.gradesystem.grade.controller;

import com.gradesystem.grade.common.ApiResponse;
import com.gradesystem.grade.common.PageResult;
import com.gradesystem.grade.dto.ChangeDtos.*;
import com.gradesystem.grade.security.CurrentUser;
import com.gradesystem.grade.security.LoginUser;
import com.gradesystem.grade.service.ChangeRequestService;
import com.gradesystem.grade.service.SystemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import org.springframework.security.access.prepost.PreAuthorize;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ChangeRequestController {
    private final ChangeRequestService service;

    @PreAuthorize("hasAuthority('score:change:list')")
    @GetMapping("/change-requests")
    public ApiResponse<PageResult<Map<String, Object>>> list(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String status, @RequestParam(required = false) String keyword, @RequestParam(required = false) Long semesterId,
            @RequestParam(required = false) Long teachingClassId, @RequestParam(required = false) Long studentId) {
        LoginUser u = CurrentUser.get(); SystemService.require(u, "score:change:list");
        return ApiResponse.ok(service.list(u, page, size, status, keyword, semesterId, teachingClassId, studentId));
    }

    @PreAuthorize("hasAuthority('score:change:list')")
    @GetMapping("/change-requests/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable long id) {
        LoginUser u = CurrentUser.get(); SystemService.require(u, "score:change:list"); return ApiResponse.ok(service.detail(u, id));
    }

    @PreAuthorize("hasAuthority('score:change:apply')")
    @PostMapping(value = "/scores/{scoreId}/change-requests", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Map<String, Object>> apply(@PathVariable long scoreId, @Valid @ModelAttribute ChangeApplyRequest request,
            @RequestPart(required = false) MultipartFile attachment) {
        LoginUser u = CurrentUser.get(); SystemService.require(u, "score:change:apply");
        return ApiResponse.ok(service.apply(u, scoreId, request, attachment));
    }

    @PreAuthorize("hasAuthority('score:change:review')")
    @PostMapping("/change-requests/{id}/approve")
    public ApiResponse<Void> approve(@PathVariable long id, @RequestBody(required = false) ChangeReviewRequest request) {
        LoginUser u = CurrentUser.get(); SystemService.require(u, "score:change:review");
        service.approve(u, id, request == null ? null : request.comment()); return ApiResponse.ok();
    }

    @PreAuthorize("hasAuthority('score:change:review')")
    @PostMapping("/change-requests/{id}/reject")
    public ApiResponse<Void> reject(@PathVariable long id, @Valid @RequestBody ChangeRejectRequest request) {
        LoginUser u = CurrentUser.get(); SystemService.require(u, "score:change:review");
        service.reject(u, id, request.reason()); return ApiResponse.ok();
    }

    @PreAuthorize("hasAuthority('score:change:list')")
    @GetMapping("/change-requests/{id}/attachment")
    public ResponseEntity<Resource> attachment(@PathVariable long id) {
        LoginUser u = CurrentUser.get(); SystemService.require(u, "score:change:list");
        Map<String, Object> file = service.attachment(u, id);
        Path path = (Path) file.get("path");
        String name = String.valueOf(file.get("name"));
        String lower = name.toLowerCase();
        MediaType type = lower.endsWith(".pdf") ? MediaType.APPLICATION_PDF : lower.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name, StandardCharsets.UTF_8).build().toString())
                .body(new FileSystemResource(path));
    }
}
