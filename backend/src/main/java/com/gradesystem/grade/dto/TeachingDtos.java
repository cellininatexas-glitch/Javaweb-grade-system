package com.gradesystem.grade.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public final class TeachingDtos {
    private TeachingDtos() { }
    public record TeachingClassRequest(@NotBlank(message="教学班代码不能为空") @Size(max=40) String code,@NotNull(message="课程不能为空") Long courseId,@NotNull(message="教师不能为空") Long teacherId,@NotNull(message="学期不能为空") Long semesterId,@NotNull @Min(1) @Max(500) Integer capacity,@NotNull BigDecimal usualRatio,@NotNull BigDecimal midtermRatio,@NotNull BigDecimal finalRatio,List<Long> classIds) { }
    public record RosterAddRequest(@NotNull(message="学生不能为空") Long studentId) { }
}