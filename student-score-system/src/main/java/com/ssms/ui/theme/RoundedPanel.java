package com.ssms.ui.theme;

import javax.swing.*;
import java.awt.*;

/**
 * 圆角面板：深色底 + 细描边，作为"卡片"容器在主题中大量使用。
 */
public class RoundedPanel extends JPanel {

    private final Color bg;
    private final int radius;
    private final Color borderColor;

    public RoundedPanel(Color bg, int radius, Color borderColor) {
        this.bg = bg;
        this.radius = radius;
        this.borderColor = borderColor;
        setOpaque(false);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth() - 1, h = getHeight() - 1;
        g2.setColor(bg);
        g2.fillRoundRect(0, 0, w, h, radius, radius);
        if (borderColor != null) {
            g2.setColor(borderColor);
            g2.drawRoundRect(0, 0, w, h, radius, radius);
        }
        g2.dispose();
        super.paintComponent(g);
    }
}
