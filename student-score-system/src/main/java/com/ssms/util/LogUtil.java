package com.ssms.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 操作日志工具：把登录、增删改等关键操作追加写入 logs/operation.log 文件，
 * 管理员端"操作日志"页面读取该文件进行展示。
 */
public class LogUtil {

    /** 日志目录 */
    private static final Path LOG_DIR  = Paths.get("logs");
    /** 日志文件 */
    private static final Path LOG_FILE = LOG_DIR.resolve("operation.log");
    /** 时间格式 */
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private LogUtil() { }

    /**
     * 记录一条操作日志，格式：[时间] [操作人(角色)] 动作：详情
     * @param operator 操作人（用户名或姓名）
     * @param action   动作名，如"登录系统"
     * @param detail   具体内容
     */
    public static void log(String operator, String action, String detail) {
        String line = String.format("[%s] [%s] %s：%s%n",
                LocalDateTime.now().format(FMT), operator, action,
                detail == null ? "" : detail);
        try {
            Files.createDirectories(LOG_DIR);
            Files.write(LOG_FILE, line.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            // 日志写入失败不影响主业务，仅打印到控制台
            System.err.println("写操作日志失败：" + e.getMessage());
        }
    }

    /** 读取全部日志内容，文件不存在时返回提示文案 */
    public static String readAll() {
        if (!Files.exists(LOG_FILE)) {
            return "暂无操作日志。";
        }
        try {
            return new String(Files.readAllBytes(LOG_FILE), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "读取日志失败：" + e.getMessage();
        }
    }

    /** 清空操作日志（管理员操作，会先记录一条"清空日志"） */
    public static void clear(String operator) {
        try {
            Files.createDirectories(LOG_DIR);
            Files.write(LOG_FILE, new byte[0],
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            log(operator, "清空日志", "操作日志已清空");
        } catch (IOException e) {
            System.err.println("清空操作日志失败：" + e.getMessage());
        }
    }
}
