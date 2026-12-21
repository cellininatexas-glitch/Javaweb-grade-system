package com.gradesystem.grade.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public final class ChangeDtos {
    private ChangeDtos() { }

    public record ChangeApplyRequest(
            @DecimalMin(value = "0", message = "新平时成绩不能低于 0") @DecimalMax(value = "100", message = "新平时成绩不能超过 100") BigDecimal newUsualScore,
            @DecimalMin(value = "0", message = "新期中成绩不能低于 0") @DecimalMax(value = "100", message = "新期中成绩不能超过 100") BigDecimal newMidtermScore,
            @DecimalMin(value = "0", message = "新期末成绩不能低于 0") @DecimalMax(value = "100", message = "新期末成绩不能超过 100") BigDecimal newFinalScore,
            @NotBlank(message = "新成绩标记不能为空") @Pattern(regexp = "NORMAL|ABSENT|DEFERRED|CHEAT", message = "新成绩标记不合法") String newMark,
            @NotBlank(message = "变更理由不能为空") @Size(max = 500, message = "变更理由不能超过 500 字") String reason) { }

    public record ChangeReviewRequest(@Size(max = 500, message = "审批意见不能超过 500 字") String comment) { }
    public record ChangeRejectRequest(@NotBlank(message = "驳回原因不能为空") @Size(max = 500, message = "驳回原因不能超过 500 字") String reason) { }
}
