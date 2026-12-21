package com.gradesystem.grade.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public final class ScoreDtos {
    private ScoreDtos() { }
    public record ScoreItem(@NotNull(message="学生ID不能为空") Long studentId,@DecimalMin(value="0",message="平时成绩不能低于 0") @DecimalMax(value="100",message="平时成绩不能超过 100") BigDecimal usualScore,@DecimalMin(value="0",message="期中成绩不能低于 0") @DecimalMax(value="100",message="期中成绩不能超过 100") BigDecimal midtermScore,@DecimalMin(value="0",message="期末成绩不能低于 0") @DecimalMax(value="100",message="期末成绩不能超过 100") BigDecimal finalScore,@Pattern(regexp="NORMAL|ABSENT|DEFERRED|CHEAT",message="成绩标记不合法") String mark,Integer version) { }
    public record ScoreBatch(@NotEmpty(message="成绩列表不能为空") @Size(max=200,message="单次最多保存 200 条") List<@Valid ScoreItem> scores) { }
    public record RejectRequest(@NotBlank(message="退回原因不能为空") @Size(max=500,message="退回原因不能超过 500 字") String reason) { }
    public record ApproveRequest(@Size(max=500,message="审核意见不能超过 500 字") String comment) { }
}