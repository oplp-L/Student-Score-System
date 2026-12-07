package com.ssms;

import com.ssms.ui.LoginFrame;
import com.ssms.util.ChartUtil;
import com.ssms.util.DbGuard;
import com.ssms.util.SwingUtil;

import javax.swing.*;
import java.awt.*;

/**
 * 程序入口：安装深色主题与图表中文字体后打开登录窗口。
 *
 * <p>同时负责两项稳定性兜底：</p>
 * <ul>
 *   <li><b>全局异常处理</b>：界面事件线程里任何未捕获异常都会弹窗提示，
 *       而不是被 Swing 静默吞掉（这会导致“点了按钮没反应”）；</li>
 *   <li><b>启动前数据库自检</b>：MySQL 未启动或表结构过旧时给出中文引导并可一键修复。</li>
 * </ul>
 */
public class Main {

    /** 程序版本（界面标题、日志与文档统一引用） */
    public static final String VERSION = SwingUtil.VERSION;

    public static void main(String[] args) {
        /* 统一使用 UTF-8，避免 Windows 默认编码导致中文乱码 */
        System.setProperty("file.encoding", "UTF-8");

        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            e.printStackTrace();
            try {
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                        "程序遇到未预期的错误：\n\n" + DbGuard.rootMessage(e)
                                + "\n\n如果无法继续使用，请关闭程序后双击 start.bat 重新启动。",
                        "程序错误", JOptionPane.ERROR_MESSAGE));
            } catch (Throwable ignore) {
                // 异常处理本身失败时不再递归
            }
        });

        SwingUtilities.invokeLater(() -> {
            try {
                com.ssms.ui.theme.Theme.install();   // FlatLaf 深色主题 + 全局样式
            } catch (Throwable t) {
                System.err.println("主题加载失败，回退默认外观：" + t.getMessage());
            }
            ChartUtil.applyChineseTheme();                // 图表全局中文字体与深色配色
            try {
                /* 启动时静默探测一次：MySQL 已在运行则预热连接，未运行则留给登录时引导 */
                if (DbGuard.pingServer()) {
                    DbGuard.warmUp();
                }
            } catch (Throwable t) {
                System.err.println("启动预热失败（不影响使用）：" + DbGuard.rootMessage(t));
            }
            LoginFrame login = new LoginFrame();
            login.setVisible(true);
            /* 确保窗口落在可见区域（高 DPI / 小屏幕下也能正常显示） */
            SwingUtil.center(login);
            if (!GraphicsEnvironment.isHeadless()) {
                login.toFront();
            }
        });
    }
}
