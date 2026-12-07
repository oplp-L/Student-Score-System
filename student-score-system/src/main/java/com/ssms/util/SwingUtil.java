package com.ssms.util;

import com.ssms.ui.theme.Theme;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

/**
 * 界面辅助工具：窗口居中与限幅、表格构建、提示框、表格列宽按内容自适应等，
 * 减少界面代码重复并规避常见显示问题（窗口超出屏幕、列名被截断等）。
 */
public class SwingUtil {

    /** 界面统一使用的中文字体（来自全局主题） */
    public static final Font FONT = Theme.FONT;
    /** 当前程序版本（界面与文档统一引用） */
    public static final String VERSION = "2.0";

    private SwingUtil() { }

    /**
     * 让窗口在屏幕中央显示，并保证不超出屏幕可用区域。
     * 小屏幕 / 高缩放（如 1366x768 + 125%）下自动收缩，避免窗口跑到屏幕外“看不见”。
     */
    public static void center(Window w) {
        Rectangle usable = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getMaximumWindowBounds();
        int ww = Math.min(w.getWidth(), usable.width - 40);
        int wh = Math.min(w.getHeight(), usable.height - 40);
        w.setSize(ww, wh);
        w.setLocation(usable.x + Math.max(0, (usable.width - ww) / 2),
                usable.y + Math.max(0, (usable.height - wh) / 2));
    }

    /**
     * 构建只读、居中、行高统一的表格（深色主题：无网格线 + 表头加粗）。
     * 表头支持拖动列宽；单元格内容过长时显示省略号，悬停可看到完整内容（Tooltip）。
     */
    public static JTable readOnlyTable(String[] columns) {
        JTable t = new JTable(new DefaultTableModel(columns, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        });
        t.setRowHeight(32);
        t.setFillsViewportHeight(true);
        t.setFont(FONT);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setDefaultRenderer(Object.class, new EllipsisRenderer());
        t.setDefaultRenderer(Number.class, new EllipsisRenderer());
        t.getTableHeader().setReorderingAllowed(false);
        t.getTableHeader().setFont(new java.awt.Font("微软雅黑", java.awt.Font.BOLD, 13));
        t.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        return t;
    }

    /** 居中显示；内容超出列宽时截断为省略号，并通过 Tooltip 展示完整内容 */
    private static class EllipsisRenderer extends DefaultTableCellRenderer {
        EllipsisRenderer() {
            setHorizontalAlignment(SwingConstants.CENTER);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean selected, boolean focused, int row, int col) {
            Object v = value;
            if (v != null) {
                String text = String.valueOf(v);
                int width = table.getColumnModel().getColumn(col).getWidth() - 16;
                if (width > 0 && getFontMetrics(table.getFont()).stringWidth(text) > width) {
                    String ellipsis = "…";
                    int limit = width - getFontMetrics(table.getFont()).stringWidth(ellipsis);
                    StringBuilder sb = new StringBuilder();
                    for (char ch : text.toCharArray()) {
                        if (getFontMetrics(table.getFont()).stringWidth(sb.toString() + ch) > limit) {
                            break;
                        }
                        sb.append(ch);
                    }
                    v = sb + ellipsis;
                }
            }
            Component comp = super.getTableCellRendererComponent(table, v, selected, focused, row, col);
            setToolTipText(value == null ? null : String.valueOf(value));
            return comp;
        }
    }

    /** 清空表格并填入数据（所有单元格统一转为字符串） */
    public static void fillTable(JTable table, Object[][] rows) {
        DefaultTableModel m = (DefaultTableModel) table.getModel();
        m.setRowCount(0);
        if (rows == null) return;
        for (Object[] row : rows) {
            Object[] line = new Object[row.length];
            for (int i = 0; i < row.length; i++) line[i] = row[i] == null ? "" : String.valueOf(row[i]);
            m.addRow(line);
        }
    }

    /**
     * 按“表头 / 内容”的最大宽度调整列宽，保证列名不被截断；
     * 总宽超出可视区域时不再压缩（由滚动条横向滚动，配合 Tooltip 查看）。
     */
    public static void fitColumns(JTable table, int[] maxWidths) {
        for (int c = 0; c < table.getColumnCount(); c++) {
            int width = 0;
            Object head = table.getColumnModel().getColumn(c).getHeaderValue();
            if (head != null) {
                width = table.getFontMetrics(table.getTableHeader().getFont())
                        .stringWidth(head.toString());
            }
            for (int r = 0; r < table.getRowCount(); r++) {
                Object v = table.getValueAt(r, c);
                if (v != null) {
                    width = Math.max(width,
                            table.getFontMetrics(table.getFont()).stringWidth(v.toString()));
                }
            }
            width += 24;
            if (maxWidths != null && c < maxWidths.length) {
                width = Math.min(width, maxWidths[c]);
            }
            table.getColumnModel().getColumn(c).setPreferredWidth(Math.max(56, width));
        }
    }

    /** 构建带文字的按钮（默认幽灵描边样式） */
    public static JButton button(String text, java.awt.event.ActionListener action) {
        JButton b = new JButton(text);
        Theme.ghost(b);
        b.addActionListener(action);
        return b;
    }

    /** 构建不可拖动的工具栏 */
    public static JToolBar toolbar() {
        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.setFont(FONT);
        return bar;
    }

    /**
     * 把一整块页面内容包进可滚动容器：内容再多也能滚动查看，不会挤压或溢出。
     * @param inner 页面内容
     */
    public static JScrollPane scrollable(JComponent inner) {
        JScrollPane sp = new JScrollPane(inner);
        sp.setBorder(null);
        sp.getVerticalScrollBar().setUnitIncrement(18);
        sp.getHorizontalScrollBar().setUnitIncrement(18);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        return sp;
    }

    /** 信息提示框 */
    public static void info(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "提示", JOptionPane.INFORMATION_MESSAGE);
    }

    /** 错误提示框 */
    public static void error(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "错误", JOptionPane.ERROR_MESSAGE);
    }

    /** 确认框，返回 true 表示用户点击了"是" */
    public static boolean confirm(Component parent, String msg) {
        return JOptionPane.showConfirmDialog(parent, msg, "确认",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    /** 弹出可滚动的大段文本（导入结果、校验明细等），长文本也不会撑破屏幕 */
    public static void showText(Component parent, String title, String text) {
        JTextArea area = new JTextArea(text, 16, 52);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(FONT);
        area.setCaretPosition(0);
        JOptionPane.showMessageDialog(parent, new JScrollPane(area), title,
                JOptionPane.INFORMATION_MESSAGE);
    }

    /**
     * 统一异常提示：把异常根因、操作位置与修复建议展示给用户，
     * 避免异常被事件线程吞掉导致“点了没反应”。
     */
    public static void showException(Component parent, String action, Throwable t) {
        String msg = "操作失败：" + action + "\n\n原因："
                + com.ssms.util.DbGuard.rootMessage(t)
                + "\n\n建议：确认数据库服务已启动（双击 start.bat 可自动启动），"
                + "且已执行 sql/schema.sql 初始化数据库。";
        error(parent, msg);
    }
}
