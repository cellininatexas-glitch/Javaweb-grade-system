package com.gradesystem.grade.dto;

import jakarta.validation.constraints.*;

import java.util.List;

public final class SystemDtos {
    private SystemDtos() { }
    public record UserRequest(@NotBlank(message = "账号不能为空") @Pattern(regexp = "^[A-Za-z0-9_]{3,30}$", message = "账号须为 3-30 位字母、数字或下划线") String username,
                              @NotBlank(message = "姓名不能为空") @Size(max = 50, message = "姓名过长") String realName,
                              @NotBlank(message = "账号类型不能为空") @Pattern(regexp = "ADMIN|TEACHER|STUDENT", message = "账号类型不合法") String userType,
                              @Pattern(regexp = "^$|^[0-9+\\-]{6,20}$", message = "联系电话格式不正确") String phone,
                              @Email(message = "邮箱格式不正确") String email,
                              @Min(value = 0, message = "状态不合法") @Max(value = 1, message = "状态不合法") Integer status) { }
    public record StatusRequest(@NotNull @Min(0) @Max(1) Integer status) { }
    public record RolePermissionsRequest(@NotNull(message = "权限列表不能为空") List<Long> permissionIds) { }
}