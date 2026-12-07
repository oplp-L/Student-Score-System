package com.ssms.ui.theme;

import javax.swing.*;
import java.awt.*;

/**
 * 全局视觉主题：深色"开发者控制台"风格。
 *
 * <p>配色参照 GitHub Dark 系：深色画布 + 高对比文字 + 电光蓝主色，
 * 辅以紫/绿/红等状态色；所有控件统一圆角、统一字体（微软雅黑）。</p>
 *
 * <p>通过 FlatLaf 3.x 的 per-component 样式（FlatLaf.style）实现按钮、
 * 输入框等控件的现代化外观，避免为每个控件手写绘制代码。</p>
 */
public final class Theme {

    // ============================ 配色 ============================
    public static final Color BG       = new Color(0x0D1117);   // 画布底色
    public static final Color PANEL    = new Color(0x161B22);   // 卡片底色
    public static final Color PANEL_2  = new Color(0x11161D);   // 表格斑马纹/次级面板
    public static final Color SIDEBAR  = new Color(0x010409);   // 侧边栏底色（更深）
    public static final Color BORDER   = new Color(0x30363D);   // 边框
    public static final Color TEXT     = new Color(0xE6EDF3);   // 主文字
    public static final Color MUTED    = new Color(0x8B949E);   // 次级文字
    public static final Color ACCENT   = new Color(0x1F6FEB);   // 主色（电光蓝）
    public static final Color ACCENT_HL= new Color(0x58A6FF);   // 主色高亮
    public static final Color PURPLE   = new Color(0xBC8CFF);   // 紫（图表/图标）
    public static final Color CYAN     = new Color(0x39C5CF);   // 青（图表/图标）
    public static final Color GREEN    = new Color(0x3FB950);   // 成功
    public static final Color RED      = new Color(0xF85149);   // 危险
    public static final Color ORANGE   = new Color(0xF0883E);   // 警告
    /** 登录页品牌区渐变 */
    public static final Color GRAD_1   = new Color(0x0B1530);
    public static final Color GRAD_2   = new Color(0x14245C);
    public static final Color GRAD_3   = new Color(0x1B2E74);

    /** 图标语义（侧边导航 / 卡片角标） */
    public enum IconKind { QUERY, TABLE, CHART, BOOK, USERS, USER, GEAR,
                           SHIELD, DOC, LIST, KEY, EXIT, DB, TERMINAL }

    private Theme() { }

    // ============================ 全局默认 ============================

    /** 全局字体 */
    public static final Font FONT = new Font("微软雅黑", Font.PLAIN, 14);
    public static final Font FONT_BOLD = FONT.deriveFont(Font.BOLD, 14f);

    /**
     * 安装 FlatLaf 深色主题与全局控件默认值（在创建任何窗口之前调用一次）。
     */
    public static void install() {
        try {
            UIManager.setLookAndFeel(new com.formdev.flatlaf.FlatDarkLaf());
        } catch (Exception e) {
            System.err.println("FlatLaf 加载失败，使用默认主题：" + e.getMessage());
        }
        /* 使用 FlatLaf 自绘标题栏（深色、圆角、现代按钮），替代系统浅色标题栏 */
        JFrame.setDefaultLookAndFeelDecorated(true);
        JDialog.setDefaultLookAndFeelDecorated(true);

        /* 全局字体 */
        UIManager.put("defaultFont", FONT);

        /* 统一圆角 */
        UIManager.put("Component.arc", 14);
        UIManager.put("Component.arrowType", "chevron");
        UIManager.put("Button.arc", 12);
        UIManager.put("TextComponent.arc", 12);
        UIManager.put("ScrollPane.arc", 14);
        UIManager.put("ProgressBar.arc", 999);

        /* 焦点描边：细线 + 高亮色 */
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Component.innerFocusWidth", 0);

        /* 表格：斑马纹、行距、表头 */
        UIManager.put("Table.alternateRowColor", PANEL_2);
        UIManager.put("Table.selectionBackground", new Color(0x1F6FEB59, true));
        UIManager.put("Table.selectionForeground", TEXT);
        UIManager.put("Table.selectionInactiveBackground", new Color(0x1F6FEB3D, true));
        UIManager.put("TableHeader.background", PANEL);
        UIManager.put("TableHeader.foreground", MUTED);
        UIManager.put("TableHeader.height", 38);
        UIManager.put("Table.rowHeight", 30);

        /* 滚动条：细圆角 */
        UIManager.put("ScrollBar.thumb", new Color(0x3A424D));
        UIManager.put("ScrollBar.thumbHover", new Color(0x4A5563));
        UIManager.put("ScrollBar.width", 12);

        /* 弹窗 */
        UIManager.put("OptionPane.messageFont", FONT);
        UIManager.put("OptionPane.buttonFont", FONT);
        UIManager.put("OptionPane.background", BG);
        UIManager.put("OptionPane.messageBackground", BG);
    }

    // ============================ 按钮样式 ============================

    /** 主按钮：电光蓝实底 */
    public static void primary(JButton b) {
        b.setFocusable(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.putClientProperty("FlatLaf.style",
                "arc: 12; borderWidth: 0; background: #1F6FEB; foreground: #FFFFFF;"
              + " hoverBackground: #388BFD; pressedBackground: #2662C9; focusedBackground: #1F6FEB");
    }

    /** 次级按钮：深色描边幽灵 */
    public static void ghost(JButton b) {
        b.setFocusable(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.putClientProperty("FlatLaf.style",
                "arc: 12; borderWidth: 1; borderColor: #30363D; background: #161B22;"
              + " foreground: #E6EDF3; hoverBackground: #1C2530; pressedBackground: #161B22;"
              + " focusedBackground: #1C2530");
    }

    /** 危险按钮：红色描边（删除/退出） */
    public static void danger(JButton b) {
        b.setFocusable(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.putClientProperty("FlatLaf.style",
                "arc: 12; borderWidth: 1; borderColor: #B62324; background: #25171B;"
              + " foreground: #F85149; hoverBackground: #3A2027; pressedBackground: #25171B;"
              + " focusedBackground: #3A2027");
    }

    // ============================ 通用组件 ============================

    /**
     * 深色圆角卡片：把任意组件包进带内边距的面板。
     */
    public static JPanel card(JComponent inner, int pad) {
        RoundedPanel p = new RoundedPanel(PANEL, 16, BORDER);
        p.setLayout(new BorderLayout(pad, pad));
        p.add(inner, BorderLayout.CENTER);
        return p;
    }

    /** 无内容包装的圆角面板 */
    public static RoundedPanel card(int pad) {
        RoundedPanel p = new RoundedPanel(PANEL, 16, BORDER);
        p.setLayout(new BorderLayout(pad, pad));
        return p;
    }

    /** 圆角芯片标签（如角色徽章、演示账号） */
    public static JComponent chip(String text, Color fg, Color bg) {
        return new Chip(text, fg, bg);
    }

    /** 数据指标卡片：图标块 + 标签 + 大号数值 */
    public static StatCard statCard(String label, IconKind kind, Color color) {
        return new StatCard(label, kind, color);
    }

    // ============================ 图标绘制 ============================

    /**
     * 用几何图形手绘线性图标（不依赖图片资源）。
     * @param x,y    图标左上角
     * @param size   图标边长
     * @param color  线条颜色
     */
    public static void drawIcon(Graphics2D g, IconKind kind, int x, int y, int size, Color color) {
        g = (Graphics2D) g.create();
        g.setColor(color);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setStroke(new BasicStroke(Math.max(1.4f, size / 13f), BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND));
        int w = size, r = w / 5;                     // 常用尺寸
        switch (kind) {
            case QUERY: {   // 放大镜
                g.drawOval(x + w/7, y + w/7, w*4/7, w*4/7);
                g.drawLine(x + w*5/7, y + w*5/7, x + w*6/7, y + w*6/7);
                break;
            }
            case TABLE: {   // 数据表
                g.drawRect(x + w/7, y + w/6, w*5/7, w*2/3);
                g.drawLine(x + w/7, y + w/3, x + w*6/7, y + w/3);
                g.drawLine(x + w*3/7, y + w/3, x + w*3/7, y + w*5/6);
                break;
            }
            case CHART: {   // 柱状图
                g.drawLine(x + w/6, y + w/6, x + w/6, y + w*5/6);
                g.drawLine(x + w/6, y + w*5/6, x + w*5/6, y + w*5/6);
                g.fillRect(x + w*3/10, y + w/2, w/7, w/3);
                g.fillRect(x + w/2, y + w/3, w/7, w/2);
                g.fillRect(x + w*7/10, y + w*2/9, w/7, w*6/9);
                break;
            }
            case BOOK: {    // 书本
                g.drawRect(x + w/5, y + w/5, w*3/5, w*4/7);
                g.drawLine(x + w/2, y + w/5, x + w/2, y + w*4/7);
                break;
            }
            case USERS: {   // 双人
                g.drawOval(x + w/5, y + w/7, w/4, w/4);
                g.drawArc(x + w/12, y + w/2, w/2, w/2, 0, 180);
                g.drawOval(x + w*5/9, y + w/5, w/4, w/4);
                g.drawArc(x + w*3/7, y + w/2, w/2, w/2, 0, 180);
                break;
            }
            case USER: {    // 单人
                g.drawOval(x + w*3/8, y + w/7, w/4, w/4);
                g.drawArc(x + w/5, y + w/2, w*3/5, w*3/5, 0, 180);
                break;
            }
            case GEAR: {    // 齿轮
                g.drawOval(x + w/4, y + w/4, w/2, w/2);
                for (int i = 0; i < 4; i++) {
                    double a = Math.PI / 4 * i + Math.PI / 8;
                    int x1 = x + w/2 + (int) (Math.cos(a) * w*2/5);
                    int y1 = y + w/2 + (int) (Math.sin(a) * w*2/5);
                    int x2 = x + w/2 + (int) (Math.cos(a) * w*3/10);
                    int y2 = y + w/2 + (int) (Math.sin(a) * w*3/10);
                    g.drawLine(x1, y1, x2, y2);
                }
                break;
            }
            case SHIELD: {  // 盾牌
                g.drawArc(x + w/5, y + w/7, w*3/5, w*3/5, 20, 140);
                g.drawLine(x + w/5, y + w*2/5, x + w/5, y + w*3/5);
                g.drawLine(x + w*4/5, y + w*2/5, x + w*4/5, y + w*3/5);
                g.drawLine(x + w/5, y + w*3/5, x + w/2, y + w*6/7);
                g.drawLine(x + w*4/5, y + w*3/5, x + w/2, y + w*6/7);
                break;
            }
            case DOC: {     // 文档
                g.drawRect(x + w/4, y + w/8, w/2, w*3/4);
                g.drawLine(x + w*3/8, y + w*3/8, x + w*5/8, y + w*3/8);
                g.drawLine(x + w*3/8, y + w/2, x + w*5/8, y + w/2);
                g.drawLine(x + w*3/8, y + w*5/8, x + w*5/8, y + w*5/8);
                break;
            }
            case LIST: {    // 日志列表
                for (int i = 0; i < 3; i++) {
                    int yy = y + w/3 + i * w/4;
                    g.fillOval(x + w/5 - 2, yy - 2, 4, 4);
                    g.drawLine(x + w*3/8, yy, x + w*4/5, yy);
                }
                break;
            }
            case KEY: {     // 钥匙
                g.drawOval(x + w/6, y + w*5/12, w/3, w/3);
                g.drawLine(x + w/2, y + w/2, x + w*6/7, y + w*2/7);
                g.drawLine(x + w*3/4, y + w*7/12, x + w*5/6, y + w*2/3);
                break;
            }
            case EXIT: {    // 退出（门+箭头）
                g.drawRect(x + w/4, y + w/6, w/3, w*2/3);
                g.drawLine(x + w*7/12, y + w/2, x + w*6/7, y + w/2);
                g.drawLine(x + w*5/7, y + w*2/5, x + w*6/7, y + w/2);
                g.drawLine(x + w*5/7, y + w*3/5, x + w*6/7, y + w/2);
                break;
            }
            case DB: {      // 数据库（圆柱）
                g.drawOval(x + w/4, y + w/8, w/2, w/4);
                g.drawLine(x + w/4, y + w/4, x + w/4, y + w*3/4);
                g.drawLine(x + w*3/4, y + w/4, x + w*3/4, y + w*3/4);
                g.drawArc(x + w/4, y + w*5/8, w/2, w/4, 0, 180);
                break;
            }
            case TERMINAL: { // 终端 >_
                g.drawRect(x + w/8, y + w/5, w*3/4, w*3/5);
                g.drawLine(x + w/4, y + w/2, x + w*3/8, y + w*5/8);
                g.drawLine(x + w*3/8, y + w*5/8, x + w/4, y + w*11/16);
                g.drawLine(x + w/2, y + w*11/16, x + w*3/4, y + w*11/16);
                break;
            }
            default: break;
        }
        g.dispose();
    }
}
