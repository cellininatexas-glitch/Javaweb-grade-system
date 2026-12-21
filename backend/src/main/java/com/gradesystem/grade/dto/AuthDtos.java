package com.gradesystem.grade.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() { }
    public record LoginRequest(@NotBlank(message = "请输入账号") @Size(max = 50, message = "账号过长") String username,
                               @NotBlank(message = "请输入密码") @Size(max = 100, message = "密码过长") String password) { }
    public record ProfileRequest(@NotBlank(message = "姓名不能为空") @Size(max = 50, message = "姓名过长") String realName,
                                 @Pattern(regexp = "^$|^[0-9+\\-]{6,20}$", message = "联系电话格式不正确") String phone,
                                 @Email(message = "邮箱格式不正确") @Size(max = 100, message = "邮箱过长") String email) { }
    public record PasswordRequest(@NotBlank(message = "请输入原密码") String oldPassword,
                                  @NotBlank(message = "请输入新密码") @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,32}$", message = "新密码须为 8-32 位且同时包含字母和数字") String newPassword) { }
}