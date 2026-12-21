package com.gradesystem.grade.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class BaseDtos {
    private BaseDtos() { }
    public record CollegeRequest(@NotBlank(message="学院代码不能为空") @Size(max=20) String code,@NotBlank(message="学院名称不能为空") @Size(max=100) String name,@Size(max=255) String description) { }
    public record MajorRequest(@NotNull(message="所属学院不能为空") Long collegeId,@NotBlank(message="专业代码不能为空") @Size(max=20) String code,@NotBlank(message="专业名称不能为空") @Size(max=100) String name,@NotNull @Min(2) @Max(8) Integer duration) { }
    public record ClassRequest(@NotNull(message="所属专业不能为空") Long majorId,@NotBlank(message="班级代码不能为空") @Size(max=30) String code,@NotBlank(message="班级名称不能为空") @Size(max=100) String name,@NotNull @Min(2000) @Max(2100) Integer grade) { }
    public record StudentRequest(@NotBlank(message="学号不能为空") @Size(max=30) String studentNo,@NotBlank(message="姓名不能为空") @Size(max=50) String name,@NotBlank @Pattern(regexp="男|女",message="性别不合法") String gender,@NotNull(message="行政班不能为空") Long classId,@NotNull @Min(2000) @Max(2100) Integer enrollmentYear,@Pattern(regexp="^$|^[0-9+\\-]{6,20}$",message="联系电话格式不正确") String phone,@Email(message="邮箱格式不正确") String email,@Min(0) @Max(1) Integer status) { }
    public record TeacherRequest(@NotBlank(message="工号不能为空") @Size(max=30) String teacherNo,@NotBlank(message="姓名不能为空") @Size(max=50) String name,@NotBlank @Pattern(regexp="男|女",message="性别不合法") String gender,@NotNull(message="学院不能为空") Long collegeId,@NotBlank(message="职称不能为空") String title,@Pattern(regexp="^$|^[0-9+\\-]{6,20}$",message="联系电话格式不正确") String phone,@Email(message="邮箱格式不正确") String email,@Min(0) @Max(1) Integer status) { }
    public record CourseRequest(@NotBlank(message="课程代码不能为空") @Size(max=20) String code,@NotBlank(message="课程名称不能为空") @Size(max=100) String name,@NotNull(message="开课学院不能为空") Long collegeId,@NotNull @DecimalMin("0.5") @DecimalMax("20.0") BigDecimal credit,@NotNull @Min(1) @Max(500) Integer hours,@NotBlank @Pattern(regexp="REQUIRED|ELECTIVE",message="课程性质不合法") String courseType,@NotBlank @Pattern(regexp="CLOSED_BOOK|OPEN_BOOK|EXAM_REFORM",message="考核方式不合法") String examType) { }
    public record SemesterRequest(@NotBlank(message="学年不能为空") @Pattern(regexp="^\\d{4}-\\d{4}$",message="学年格式应为 2026-2027") String academicYear,@NotNull @Min(1) @Max(2) Integer term,@NotBlank(message="学期名称不能为空") String name,@NotNull LocalDate startDate,@NotNull LocalDate endDate,@NotNull LocalDateTime selectStart,@NotNull LocalDateTime selectEnd,@NotNull LocalDateTime entryStart,@NotNull LocalDateTime entryEnd,Integer isCurrent) { }
}