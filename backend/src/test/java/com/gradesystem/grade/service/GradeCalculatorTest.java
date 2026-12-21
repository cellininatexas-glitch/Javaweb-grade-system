package com.gradesystem.grade.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("成绩计算规则单元测试")
class GradeCalculatorTest {
    private static final BigDecimal U20 = new BigDecimal("20");
    private static final BigDecimal M30 = new BigDecimal("30");
    private static final BigDecimal F50 = new BigDecimal("50");

    private static BigDecimal d(String value) { return new BigDecimal(value); }

    @Test
    @DisplayName("UT-01 平时/期中/期末按比例加权并 HALF_UP 保留两位")
    void computesWeightedTotalWithHalfUp() {
        BigDecimal total = GradeCalculator.compute(d("89.95"), d("92.34"), d("78.56"), U20, M30, F50, "NORMAL");
        assertEquals(d("84.97"), total);
    }

    @Test
    @DisplayName("UT-02 期中比例为 0 时允许不填期中成绩")
    void allowsNullMidtermWhenRatioIsZero() {
        BigDecimal total = GradeCalculator.compute(d("80"), null, d("70"), d("40"), BigDecimal.ZERO, d("60"), "NORMAL");
        assertEquals(d("74.00"), total);
    }

    @Test
    @DisplayName("UT-03 缺考按 0.00 归档，即使各分项为空")
    void absentAlwaysZero() {
        assertEquals(d("0.00"), GradeCalculator.compute(null, null, null, U20, M30, F50, "ABSENT"));
    }

    @Test
    @DisplayName("UT-04 作弊按 0.00 归档")
    void cheatAlwaysZero() {
        assertEquals(d("0.00"), GradeCalculator.compute(d("90"), d("90"), d("90"), U20, M30, F50, "CHEAT"));
    }

    @Test
    @DisplayName("UT-05 缓考总评为空且不参与统计")
    void deferredReturnsNull() {
        assertNull(GradeCalculator.compute(null, null, null, U20, M30, F50, "DEFERRED"));
    }

    @Test
    @DisplayName("UT-06 正常成绩缺少平时成绩时报错")
    void normalRequiresUsualScore() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> GradeCalculator.compute(null, d("80"), d("80"), U20, M30, F50, "NORMAL"));
        assertEquals("正常成绩必须填写平时成绩", ex.getMessage());
    }

    @Test
    @DisplayName("UT-07 正常成绩缺少期末成绩时报错")
    void normalRequiresFinalScore() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> GradeCalculator.compute(d("80"), d("80"), null, U20, M30, F50, "NORMAL"));
        assertEquals("正常成绩必须填写期末成绩", ex.getMessage());
    }

    @Test
    @DisplayName("UT-08 期中占比大于 0 时必须填写期中成绩")
    void normalRequiresMidtermWhenRatioPositive() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> GradeCalculator.compute(d("80"), null, d("80"), U20, M30, F50, "NORMAL"));
        assertEquals("当前教学班期中占比大于 0，必须填写期中成绩", ex.getMessage());
    }

    @Test
    @DisplayName("UT-09 不支持的成绩标记会被拒绝")
    void rejectsUnknownMark() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> GradeCalculator.compute(d("80"), d("80"), d("80"), U20, M30, F50, "PASS"));
        assertEquals("成绩标记不合法", ex.getMessage());
    }

    @ParameterizedTest(name = "[{index}] {0} 分超出范围")
    @ValueSource(strings = {"-0.01", "100.01", "120"})
    @DisplayName("UT-10 百分制分项成绩必须在 0-100 内")
    void rejectsOutOfRangeScores(String value) {
        assertThrows(IllegalArgumentException.class,
                () -> GradeCalculator.validateRange(d(value), "平时成绩"));
    }

    @ParameterizedTest(name = "[{index}] 分项={0}/{1}/{2}")
    @CsvSource({"20,30,49", "21,30,50", "0,0,0", "50,50,1"})
    @DisplayName("UT-11 三项比例之和不是 100 时拒绝")
    void rejectsRatioSumNotHundred(String u, String m, String f) {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> GradeCalculator.validateRatios(d(u), d(m), d(f)));
        assertEquals("平时、期中、期末比例之和必须为 100%", ex.getMessage());
    }

    @Test
    @DisplayName("UT-12 任一比例为负时拒绝")
    void rejectsNegativeRatio() {
        assertThrows(IllegalArgumentException.class,
                () -> GradeCalculator.validateRatios(d("-1"), d("41"), d("60")));
    }

    @Test
    @DisplayName("UT-13 任一比例超过 100 时拒绝")
    void rejectsRatioAboveHundred() {
        assertThrows(IllegalArgumentException.class,
                () -> GradeCalculator.validateRatios(d("101"), d("-1"), d("0")));
    }

    @Test
    @DisplayName("UT-14 任一比例为 null 时拒绝")
    void rejectsNullRatio() {
        assertThrows(IllegalArgumentException.class,
                () -> GradeCalculator.validateRatios(U20, null, F50));
    }

    @ParameterizedTest(name = "[{index}] {0} -> {1}")
    @CsvSource({
            "100,4.0", "90,4.0", "89.99,3.7", "85,3.7", "84.99,3.3", "82,3.3",
            "81.99,3.0", "78,3.0", "77.99,2.7", "75,2.7", "74.99,2.3", "72,2.3",
            "71.99,2.0", "68,2.0", "67.99,1.5", "64,1.5", "63.99,1.0", "60,1.0",
            "59.99,0", "59.5,0", "0,0"
    })
    @DisplayName("UT-15 阶梯绩点覆盖全部临界值")
    void mapsStepGradePoint(String total, String expected) {
        assertEquals(0, d(expected).compareTo(GradeCalculator.gradePoint(d(total))));
    }

    @Test
    @DisplayName("UT-16 总评为空时绩点为空")
    void nullTotalHasNullGradePoint() {
        assertNull(GradeCalculator.gradePoint(null));
    }

    @Test
    @DisplayName("UT-17 GPA 按学分加权并排除总评为空课程")
    void gpaWeightsCreditsAndExcludesNullTotals() {
        GradeCalculator.GpaResult result = GradeCalculator.gpa(List.of(
                new GradeCalculator.GpaItem(d("3"), d("90")),
                new GradeCalculator.GpaItem(d("2"), d("80")),
                new GradeCalculator.GpaItem(d("4"), null)
        ));
        assertEquals(d("3.60"), result.gpa());
        assertEquals(d("5"), result.earnedCredits());
        assertEquals(d("86.00"), result.weightedAverage());
    }

    @Test
    @DisplayName("UT-18 无有效课程或全为零学分时 GPA 安全返回 0")
    void gpaWithoutCreditsIsZero() {
        GradeCalculator.GpaResult empty = GradeCalculator.gpa(List.of());
        GradeCalculator.GpaResult nullTotal = GradeCalculator.gpa(List.of(new GradeCalculator.GpaItem(d("3"), null)));
        GradeCalculator.GpaResult zeroCredit = GradeCalculator.gpa(List.of(new GradeCalculator.GpaItem(BigDecimal.ZERO, d("90"))));
        assertEquals(d("0"), empty.gpa());
        assertEquals(d("0"), empty.weightedAverage());
        assertEquals(d("0"), nullTotal.gpa());
        assertEquals(d("0"), zeroCredit.gpa());
    }

    @Test
    @DisplayName("UT-19 加权绩点使用 HALF_UP 保留两位")
    void gpaRoundsHalfUp() {
        GradeCalculator.GpaResult result = GradeCalculator.gpa(List.of(
                new GradeCalculator.GpaItem(d("1"), d("89")),
                new GradeCalculator.GpaItem(d("1"), d("88")),
                new GradeCalculator.GpaItem(d("1"), d("60"))
        ));
        assertEquals(d("2.80"), result.gpa());
    }
}