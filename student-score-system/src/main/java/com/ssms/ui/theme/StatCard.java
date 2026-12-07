package com.ssms.ui.theme;

import javax.swing.*;
import java.awt.*;

/**
 * 数据指标卡片：左侧彩色图标块，右侧"标签 + 大号数值"。
 * 数值通过 {@link #setValue(String)} 动态刷新。
 */
public class StatCard extends RoundedPanel {

    private final JLabel valueLabel;

    public StatCard(String label, Theme.IconKind kind, Color color) {
        super(Theme.PANEL, 16, Theme.BORDER);
        setLayout(new BorderLayout(14, 0));
        setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

        /* 左侧图标块 */
        JPanel iconBlock = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 26));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                int s = Math.min(getWidth(), getHeight());
                Theme.drawIcon(g2, kind, (getWidth() - s*2/3) / 2, (getHeight() - s*2/3) / 2,
                        s*2/3, color);
                g2.dispose();
            }
        };
        iconBlock.setOpaque(false);
        iconBlock.setPreferredSize(new Dimension(48, 48));
        add(iconBlock, BorderLayout.WEST);

        /* 右侧文字列 */
        JPanel text = new JPanel(new GridLayout(2, 1, 2, 2));
        text.setOpaque(false);
        JLabel lb = new JLabel(label);
        lb.setFont(new Font("微软雅黑", Font.PLAIN, 13));
        lb.setForeground(Theme.MUTED);
        valueLabel = new JLabel("-", SwingConstants.LEFT);
        valueLabel.setFont(new Font("微软雅黑", Font.BOLD, 24));
        valueLabel.setForeground(Theme.TEXT);
        text.add(lb);
        text.add(valueLabel);
        add(text, BorderLayout.CENTER);
    }

    /** 刷新数值 */
    public void setValue(String v) {
        valueLabel.setText(v);
    }

    /** 链式便捷：设置数值并返回自身 */
    public StatCard setValueChain(String v) {
        setValue(v);
        return this;
    }
}
