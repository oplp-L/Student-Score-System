package com.ssms.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 成绩计算工具：绩点换算、平均分、加权平均分、及格率等。
 *
 * <p>绩点采用常见的 4.0 五段十级制：</p>
 * <pre>
 * 90-100 -> 4.0   85-89 -> 3.7   82-84 -> 3.3   78-81 -> 3.0   75-77 -> 2.7
 * 72-74 -> 2.3    68-71 -> 2.0   64-67 -> 1.5   60-63 -> 1.0   <60 -> 0
 * </pre>
 */
public class GPACalUtil {

    private GPACalUtil() { }

    /** 百分制成绩 -> 绩点 */
    public static double toGradePoint(double score) {
        if (score >= 90) return 4.0;
        if (score >= 85) return 3.7;
        if (score >= 82) return 3.3;
        if (score >= 78) return 3.0;
        if (score >= 75) return 2.7;
        if (score >= 72) return 2.3;
        if (score >= 68) return 2.0;
        if (score >= 64) return 1.5;
        if (score >= 60) return 1.0;
        return 0.0;
    }

    /** 加权 GPA：Σ(绩点×学分) / Σ学分，保留 2 位小数 */
    public static double weightedGPA(double[] gradePoints, double[] credits) {
        double sum = 0, creditSum = 0;
        for (int i = 0; i < gradePoints.length; i++) {
            sum       += gradePoints[i] * credits[i];
            creditSum += credits[i];
        }
        if (creditSum == 0) return 0.0;
        return BigDecimal.valueOf(sum / creditSum)
                .setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    /** 算术平均分，保留 1 位小数 */
    public static double average(double[] scores) {
        if (scores == null || scores.length == 0) return 0.0;
        double sum = 0;
        for (double s : scores) sum += s;
        return BigDecimal.valueOf(sum / scores.length)
                .setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    /** 及格率（百分数，保留 1 位小数） */
    public static double passRate(double[] scores) {
        if (scores == null || scores.length == 0) return 0.0;
        int pass = 0;
        for (double s : scores) if (s >= 60) pass++;
        return BigDecimal.valueOf(pass * 100.0 / scores.length)
                .setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    /** 分数段统计，区间为 [0,60) [60,70) [70,80) [80,90) [90,100] */
    public static int[] distribution(double[] scores) {
        int[] seg = new int[5];
        if (scores == null) return seg;
        for (double s : scores) {
            if (s < 60)        seg[0]++;
            else if (s < 70)   seg[1]++;
            else if (s < 80)   seg[2]++;
            else if (s < 90)   seg[3]++;
            else               seg[4]++;
        }
        return seg;
    }
}
