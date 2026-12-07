package com.ssms.service;

import java.util.ArrayList;
import java.util.List;

/**
 * Excel 批量导入结果：成功条数 + 逐行失败明细。
 */
public class ImportResult {
    /** 成功导入的行数 */
    private int successCount;
    /** 失败明细，每行格式："第 3 行：学号 2022010199 不存在" */
    private List<String> failures = new ArrayList<>();

    public void addFailure(int rowNo, String reason) {
        failures.add("第 " + rowNo + " 行：" + reason);
    }

    public void incSuccess() { successCount++; }
    public int getSuccessCount() { return successCount; }
    public List<String> getFailures() { return failures; }

    /** 是否全部成功 */
    public boolean isAllSuccess() { return failures.isEmpty(); }

    /** 生成用于弹窗展示的完整报告文本 */
    public String report() {
        StringBuilder sb = new StringBuilder();
        sb.append("导入完成：成功 ").append(successCount).append(" 条，失败 ").append(failures.size()).append(" 条");
        if (!failures.isEmpty()) {
            sb.append("。失败明细：\n");
            for (String f : failures) sb.append(f).append('\n');
        }
        return sb.toString();
    }
}
