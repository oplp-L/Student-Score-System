package com.ssms.ui.theme;

import javax.swing.*;
import java.awt.*;

/**
 * 圆角芯片标签：用于角色徽章、演示账号、状态标签等小元素。
 */
class Chip extends JComponent {

    private final String text;
    private final Color fg;
    private final Color bg;
    private final boolean bordered;

    /** 供 Theme 与登录页使用 */
    Chip(String text, Color fg, Color bg) {
        this(text, fg, bg, true);
    }

    Chip(String text, Color fg, Color bg, boolean bordered) {
        this.text = text;
        this.fg = fg;
        this.bg = bg;
        this.bordered = bordered;
        setOpaque(false);
        Font f = new Font("微软雅黑", Font.PLAIN, 12);
        setFont(f);
        FontMetrics fm = getFontMetrics(f);
        int tw = fm.stringWidth(text);
        setPreferredSize(new Dimension(tw + 24, fm.getHeight() + 10));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth() - 1, h = getHeight() - 1;
        g2.setColor(bg);
        g2.fillRoundRect(0, 0, w, h, h, h);
        if (bordered) {
            g2.setColor(new Color(bg.getRed(), bg.getGreen(), bg.getBlue(), 120));
            g2.drawRoundRect(0, 0, w, h, h, h);
        }
        g2.setColor(fg);
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(text, (w - fm.stringWidth(text)) / 2,
                (h - fm.getHeight()) / 2 + fm.getAscent());
        g2.dispose();
    }
}
