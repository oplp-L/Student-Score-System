package com.ssms.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * 安全工具类：密码使用 SHA-256 单向摘要后入库，数据库中不保存明文。
 */
public class SecurityUtil {

    private SecurityUtil() { }

    /**
     * 计算字符串的 SHA-256 摘要（64 位十六进制小写）
     * @param text 明文
     * @return 摘要十六进制字符串；输入为 null 时返回空串
     */
    public static String sha256(String text) {
        if (text == null) {
            return "";
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(64);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            // SHA-256 为 JDK 内置算法，正常情况不会抛出
            throw new RuntimeException("SHA-256 计算失败", e);
        }
    }
}
