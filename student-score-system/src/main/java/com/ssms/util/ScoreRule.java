package com.ssms.util;

import java.math.BigDecimal;

/**
 * 成绩录入规则：百分制 0-100，可带一位小数。
 * 界面录入与 Excel 导入共用同一套校验，保证规则一致。
 */
public final class ScoreRule {

    public static final BigDecimal MIN = BigDecimal.ZERO;
    public static final BigDecimal MAX = new BigDecimal("100");

    private ScoreRule() { }

    /**
     * 把成绩文本解析为合法的百分制成绩
     * @param text 成绩文本
     * @return 成绩值
     * @throws IllegalArgumentException 文本不是数字或超出 0-100 时抛出，消息即失败原因
     */
    public static BigDecimal parse(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("成绩为空");
        }
        BigDecimal value;
        try {
            value = new BigDecimal(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("成绩 \"" + text.trim() + "\" 不是有效数字");
        }
        if (value.compareTo(MIN) < 0 || value.compareTo(MAX) > 0) {
            throw new IllegalArgumentException("成绩 " + text.trim() + " 超出 0-100 范围");
        }
        return value;
    }

    /** 文本是否为空（空白视为未录入） */
    public static boolean isBlank(String text) {
        return text == null || text.trim().isEmpty();
    }
}
