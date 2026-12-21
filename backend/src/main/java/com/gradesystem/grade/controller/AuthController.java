package com.gradesystem.grade.controller;

import com.gradesystem.grade.common.ApiResponse;
import com.gradesystem.grade.dto.AuthDtos.*;
import com.gradesystem.grade.security.CurrentUser;
import com.gradesystem.grade.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    @PostMapping("/login") public ApiResponse<Map<String,Object>> login(@Valid @RequestBody LoginRequest req) { return ApiResponse.ok(authService.login(req)); }
    @GetMapping("/me") public ApiResponse<Map<String,Object>> me() { return ApiResponse.ok(authService.me(CurrentUser.get().id())); }
    @PutMapping("/profile") public ApiResponse<Map<String,Object>> profile(@Valid @RequestBody ProfileRequest req) { return ApiResponse.ok(authService.updateProfile(CurrentUser.get(), req)); }
    @PutMapping("/password") public ApiResponse<Void> password(@Valid @RequestBody PasswordRequest req) { authService.changePassword(CurrentUser.get(), req); return ApiResponse.ok(); }
    @PostMapping("/logout") public ApiResponse<Void> logout() { authService.logout(CurrentUser.get()); return ApiResponse.ok(); }
}