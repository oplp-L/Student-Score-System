package com.ssms.ui.theme;

import com.ssms.model.User;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * 左侧导航栏：品牌标识 + 导航项（线性图标 + 文字，选中态为圆角药丸）
 * + 底部用户卡与"修改密码 / 退出登录"操作。
 *
 * <p>导航项为自绘组件：hover 高亮、选中项显示左侧指示条与浅蓝底色。</p>
 */
public class SideBar extends JPanel {

    /** 选中/退出回调 */
    public interface SelectListener {
        void onSelect(int index);
        default void onLogout() { }
    }

    private static final int ITEM_H = 46;

    private final List<String> labels = new ArrayList<>();
    private final List<Theme.IconKind> kinds = new ArrayList<>();
    private int selected = -1;
    private int hover = -1;
    private SelectListener listener;

    /** 导航项画布（自绘区域） */
    private final JPanel canvas = new JPanel() {
        @Override protected void paintComponent(Graphics g) {
            g.setColor(SideBar.this.getBackground());
            g.fillRect(0, 0, getWidth(), getHeight());
            paintItems((Graphics2D) g);
        }
    };

    public SideBar(User user, String roleTitle) {
        setLayout(new BorderLayout());
        setBackground(Theme.SIDEBAR);
        setPreferredSize(new Dimension(228, 0));

        /* ---- 品牌区 ---- */
        JPanel brand = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                /* 渐变方块 Logo */
                GradientPaint gp = new GradientPaint(0, 0, Theme.ACCENT,
                        44, 44, Theme.PURPLE);
                g2.setPaint(gp);
                g2.fillRoundRect(0, 0, 44, 44, 14, 14);
                g2.setColor(Color.WHITE);
                g2.setFont(new Font("微软雅黑", Font.BOLD, 22));
                g2.drawString("成", 11, 30);
                g2.dispose();
            }
        };
        brand.setOpaque(false);
        brand.setPreferredSize(new Dimension(76, 84));
        brand.setBackground(Theme.SIDEBAR);
        JPanel brandText = new JPanel(new GridLayout(2, 1, 0, 2));
        brandText.setOpaque(false);
        brandText.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 0));
        JLabel t1 = new JLabel("学生成绩管理系统");
        t1.setFont(new Font("微软雅黑", Font.BOLD, 15));
        t1.setForeground(Theme.TEXT);
        JLabel t2 = new JLabel("SSMS · " + roleTitle);
        t2.setFont(new Font("Consolas", Font.PLAIN, 11));
        t2.setForeground(Theme.MUTED);
        brandText.add(t1);
        brandText.add(t2);
        JPanel brandWrap = new JPanel(new BorderLayout());
        brandWrap.setOpaque(false);
        brandWrap.setBackground(Theme.SIDEBAR);
        brandWrap.setBorder(BorderFactory.createEmptyBorder(20, 14, 12, 8));
        brandWrap.add(brand, BorderLayout.WEST);
        brandWrap.add(brandText, BorderLayout.CENTER);
        brandWrap.setPreferredSize(new Dimension(228, 96));
        add(brandWrap, BorderLayout.NORTH);

        /* ---- 导航项画布 ---- */
        canvas.setOpaque(false);
        canvas.setBackground(Theme.SIDEBAR);
        MouseAdapter navMouse = new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int idx = e.getY() / ITEM_H;
                if (idx >= 0 && idx < labels.size() && listener != null) {
                    listener.onSelect(idx);
                }
            }
            @Override public void mouseMoved(MouseEvent e) {
                hover = e.getY() / ITEM_H;
                if (hover >= labels.size()) hover = -1;
                canvas.repaint();
            }
            @Override public void mouseExited(MouseEvent e) {
                hover = -1;
                canvas.repaint();
            }
        };
        canvas.addMouseListener(navMouse);
        canvas.addMouseMotionListener(navMouse);
        /* 导航项用滚动容器承载：小屏幕下项多时仍可滚动，不会挤压底部用户卡 */
        JScrollPane navScroll = new JScrollPane(canvas);
        navScroll.setBorder(null);
        navScroll.setOpaque(false);
        navScroll.getViewport().setOpaque(false);
        navScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        navScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        navScroll.getVerticalScrollBar().setUnitIncrement(20);
        navScroll.getVerticalScrollBar().setPreferredSize(new Dimension(6, 0));
        add(navScroll, BorderLayout.CENTER);

        /* ---- 底部用户卡与操作 ---- */
        JPanel south = new JPanel();
        south.setOpaque(false);
        south.setBackground(Theme.SIDEBAR);
        south.setLayout(new BoxLayout(south, BoxLayout.Y_AXIS));
        south.setBorder(BorderFactory.createEmptyBorder(6, 14, 14, 14));

        RoundedPanel userCard = new RoundedPanel(Theme.PANEL, 14, Theme.BORDER);
        userCard.setLayout(new BorderLayout(8, 0));
        userCard.setPreferredSize(new Dimension(200, 58));
        JPanel avatar = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(0x1F6FEB59, true));
                g2.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
                Theme.drawIcon(g2, Theme.IconKind.USER, 5, 5, getWidth() - 10, Theme.ACCENT_HL);
                g2.dispose();
            }
        };
        avatar.setOpaque(false);
        avatar.setPreferredSize(new Dimension(34, 34));
        avatar.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
        userCard.add(avatar, BorderLayout.WEST);
        JPanel userInfo = new JPanel(new GridLayout(2, 1, 0, 1));
        userInfo.setOpaque(false);
        JLabel uname = new JLabel(user.getUsername());
        uname.setFont(new Font("微软雅黑", Font.BOLD, 13));
        uname.setForeground(Theme.TEXT);
        JLabel urole = new JLabel(user.getRoleName());
        urole.setFont(new Font("微软雅黑", Font.PLAIN, 11));
        urole.setForeground(Theme.MUTED);
        userInfo.add(uname);
        userInfo.add(urole);
        userCard.add(userInfo, BorderLayout.CENTER);
        userCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        south.add(userCard);
        south.add(Box.createVerticalStrut(10));

        JButton pwdBtn = new JButton("修改密码");
        Theme.ghost(pwdBtn);
        pwdBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        pwdBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        south.add(pwdBtn);
        south.add(Box.createVerticalStrut(8));
        JButton exitBtn = new JButton("退出登录");
        Theme.danger(exitBtn);
        exitBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        exitBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        south.add(exitBtn);
        south.add(Box.createVerticalStrut(6));
        JLabel ver = new JLabel("SSMS v" + com.ssms.util.SwingUtil.VERSION + " · Java 8 + Swing");
        ver.setFont(new Font("Consolas", Font.PLAIN, 10));
        ver.setForeground(new Color(0x6E7681));
        ver.setAlignmentX(Component.LEFT_ALIGNMENT);
        south.add(ver);

        pwdBtn.addActionListener(e ->
                new com.ssms.ui.ChangePasswordDialog(
                        (java.awt.Frame) SwingUtilities.getWindowAncestor(this),
                        user.getUsername()).setVisible(true));
        exitBtn.addActionListener(e -> {
            if (listener != null) listener.onLogout();
        });

        add(south, BorderLayout.SOUTH);
    }

    public void setListener(SelectListener l) {
        this.listener = l;
    }

    /** 追加导航项 */
    public void addItem(String label, Theme.IconKind kind) {
        labels.add(label);
        kinds.add(kind);
        canvas.setPreferredSize(new Dimension(228, labels.size() * ITEM_H + 16));
        canvas.revalidate();
        canvas.repaint();
    }

    /** 程序化选中某项（不触发回调） */
    public void setSelected(int i) {
        this.selected = i;
        canvas.repaint();
    }

    /** 自绘导航项列表 */
    private void paintItems(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (int i = 0; i < labels.size(); i++) {
            int y = i * ITEM_H + 8;
            boolean sel = i == selected;
            boolean hov = i == hover;

            if (sel) {
                g2.setColor(new Color(0x1F6FEB33, true));
                g2.fillRoundRect(12, y, 204, ITEM_H - 10, 12, 12);
                g2.setColor(Theme.ACCENT_HL);
                g2.fillRoundRect(12, y + 8, 4, ITEM_H - 26, 3, 3);
            } else if (hov) {
                g2.setColor(new Color(0xFFFFFF0F, true));
                g2.fillRoundRect(12, y, 204, ITEM_H - 10, 12, 12);
            }
            Color c = sel ? Theme.ACCENT_HL : (hov ? Theme.TEXT : Theme.MUTED);
            Theme.drawIcon(g2, kinds.get(i), 24, y + (ITEM_H - 10 - 22) / 2, 22, c);
            g2.setColor(sel ? Theme.TEXT : Theme.MUTED);
            g2.setFont(sel ? Theme.FONT_BOLD : Theme.FONT);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(labels.get(i), 58, y + (ITEM_H - 10 + fm.getAscent()) / 2 - 1);
        }
    }
}
