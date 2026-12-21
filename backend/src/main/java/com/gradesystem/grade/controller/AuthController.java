package com.gradesystem.grade.controller;

import com.gradesystem.grade.common.ApiResponse;
import com.gradesystem.grade.dto.AuthDtos.*;
import com.gradesystem.grade.security.CurrentUser;
import com.gradesystem.grade.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import org.springframework.security.access.prepost.PreAuthorize;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    @PostMapping("/login") public ApiResponse<Map<String,Object>> login(@Valid @RequestBody LoginRequest req) { return ApiResponse.ok(authService.login(req)); }
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/me") public ApiResponse<Map<String,Object>> me() { return ApiResponse.ok(authService.me(CurrentUser.get().id())); }
    @PreAuthorize("hasAuthority('profile:view')")
    @PutMapping("/profile") public ApiResponse<Map<String,Object>> profile(@Valid @RequestBody ProfileRequest req) { return ApiResponse.ok(authService.updateProfile(CurrentUser.get(), req)); }
    @PreAuthorize("hasAuthority('profile:password')")
    @PutMapping("/password") public ApiResponse<Void> password(@Valid @RequestBody PasswordRequest req) { authService.changePassword(CurrentUser.get(), req); return ApiResponse.ok(); }
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/logout") public ApiResponse<Void> logout() { authService.logout(CurrentUser.get()); return ApiResponse.ok(); }
}