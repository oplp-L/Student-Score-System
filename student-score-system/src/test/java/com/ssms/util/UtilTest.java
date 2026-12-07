package com.ssms.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 工具层单元测试（不依赖数据库）：
 * SHA-256 摘要、绩点换算边界值、成绩录入规则、分数段统计。
 */
@DisplayName("工具层单元测试")
class UtilTest {

    // ============================ SHA-256 ============================

    @Test
    @DisplayName("TC-01 SHA-256 摘要与预期值一致（admin123）")
    void sha256KnownValue() {
        assertEquals("240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9",
                SecurityUtil.sha256("admin123"));
    }

    @Test
    @DisplayName("TC-02 SHA-256 相同输入结果一致、不同输入结果不同")
    void sha256Properties() {
        assertEquals(SecurityUtil.sha256("abc"), SecurityUtil.sha256("abc"));
        assertNotEquals(SecurityUtil.sha256("abc"), SecurityUtil.sha256("abd"));
        assertEquals("", SecurityUtil.sha256(null));
    }

    // ============================ 绩点边界值 ============================

    @Test
    @DisplayName("TC-03 绩点换算：各段起点")
    void gradePointSegmentStart() {
        assertEquals(4.0, GPACalUtil.toGradePoint(90));
        assertEquals(3.7, GPACalUtil.toGradePoint(85));
        assertEquals(3.3, GPACalUtil.toGradePoint(82));
        assertEquals(3.0, GPACalUtil.toGradePoint(78));
        assertEquals(2.7, GPACalUtil.toGradePoint(75));
        assertEquals(2.3, GPACalUtil.toGradePoint(72));
        assertEquals(2.0, GPACalUtil.toGradePoint(68));
        assertEquals(1.5, GPACalUtil.toGradePoint(64));
        assertEquals(1.0, GPACalUtil.toGradePoint(60));
    }

    @Test
    @DisplayName("TC-04 绩点换算：各段终点与不及格")
    void gradePointSegmentEnd() {
        assertEquals(3.7, GPACalUtil.toGradePoint(89.9));
        assertEquals(3.3, GPACalUtil.toGradePoint(84.9));
        assertEquals(1.0, GPACalUtil.toGradePoint(63.9));
        assertEquals(0.0, GPACalUtil.toGradePoint(59.9));
        assertEquals(0.0, GPACalUtil.toGradePoint(0));
        assertEquals(4.0, GPACalUtil.toGradePoint(100));
    }

    @Test
    @DisplayName("TC-05 加权 GPA：(4.0×4 + 3.0×2) / 6 = 3.67")
    void weightedGPA() {
        assertEquals(3.67, GPACalUtil.weightedGPA(new double[]{4.0, 3.0},
                new double[]{4.0, 2.0}), 1e-9);
    }

    @Test
    @DisplayName("TC-06 平均分与及格率计算")
    void averageAndPassRate() {
        double[] scores = {85, 55, 70, 92};
        assertEquals(75.5, GPACalUtil.average(scores), 1e-9);
        assertEquals(75.0, GPACalUtil.passRate(scores), 1e-9);
        assertArrayEquals(new int[]{1, 0, 1, 1, 1}, GPACalUtil.distribution(scores));
    }

    // ============================ 成绩录入规则 ============================

    @Test
    @DisplayName("TC-07 成绩解析：合法值（0、100、88.5）")
    void scoreParseValid() {
        assertEquals(0, ScoreRule.parse("0").compareTo(BigDecimal.ZERO));
        assertEquals(0, ScoreRule.parse("100").compareTo(new BigDecimal("100")));
        assertEquals(0, ScoreRule.parse(" 88.5 ").compareTo(new BigDecimal("88.5")));
    }

    @Test
    @DisplayName("TC-08 成绩解析：越界值报错")
    void scoreParseOutOfRange() {
        assertThrows(IllegalArgumentException.class, () -> ScoreRule.parse("-1"));
        assertThrows(IllegalArgumentException.class, () -> ScoreRule.parse("100.1"));
        assertThrows(IllegalArgumentException.class, () -> ScoreRule.parse("101"));
    }

    @Test
    @DisplayName("TC-09 成绩解析：非法文本报错")
    void scoreParseInvalid() {
        assertThrows(IllegalArgumentException.class, () -> ScoreRule.parse("abc"));
        assertThrows(IllegalArgumentException.class, () -> ScoreRule.parse(""));
        assertThrows(IllegalArgumentException.class, () -> ScoreRule.parse(null));
    }
}
