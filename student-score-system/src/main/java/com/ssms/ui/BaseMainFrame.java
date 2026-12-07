package com.ssms.ui;

import com.ssms.model.User;
import com.ssms.ui.theme.SideBar;
import com.ssms.ui.theme.Theme;
import com.ssms.util.LogUtil;
import com.ssms.util.SwingUtil;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 三种角色主界面的公共框架：
 * <pre>
 * ┌──────────┬──────────────────────────────┐
 * │ 侧边导航  │  页头（当前页标题 / 副标题）    │
 * │ (品牌区)  ├──────────────────────────────┤
 * │ 导航项    │  页面内容（CardLayout 切换）   │
 * │ 用户卡    │                              │
 * └──────────┴──────────────────────────────┘
 * </pre>
 * 子类通过 {@link #addPage} 注册页面，侧边栏点击即切换。
 */
public abstract class BaseMainFrame extends JFrame {

    protected final User user;

    /** 页面描述 */
    public static class Page {
        public final String title;
        public final String subtitle;
        public final Theme.IconKind icon;
        public final JComponent component;
        Page(String title, String subtitle, Theme.IconKind icon, JComponent component) {
            this.title = title;
            this.subtitle = subtitle;
            this.icon = icon;
            this.component = component;
        }
    }

    private final List<Page> pages = new ArrayList<>();
    private final SideBar sidebar;
    private final CardLayout cards = new CardLayout();
    private final JPanel cardHost = new JPanel(cards);
    private final JLabel heroTitle = new JLabel();
    private final JLabel heroSub = new JLabel();

    protected BaseMainFrame(User user, String roleTitle, int width, int height) {
        this.user = user;
        setTitle("学生成绩管理系统 - " + roleTitle + "（" + user.getUsername() + "）");
        setSize(width, height);
        setMinimumSize(new Dimension(980, 620));
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        sidebar = new SideBar(user, roleTitle);
        sidebar.setListener(new SideBar.SelectListener() {
            @Override public void onSelect(int index) { selectPage(index); }
            @Override public void onLogout() { logout(); }
        });
        add(sidebar, BorderLayout.WEST);

        /* 页头：当前页标题 + 副标题 + 角色徽章 */
        JPanel hero = new JPanel(new BorderLayout(12, 2));
        hero.setBackground(Theme.BG);
        hero.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(18, 26, 14, 26)));
        JPanel text = new JPanel(new GridLayout(2, 1, 0, 3));
        text.setOpaque(false);
        heroTitle.setFont(new Font("微软雅黑", Font.BOLD, 21));
        heroTitle.setForeground(Theme.TEXT);
        heroSub.setFont(new Font("微软雅黑", Font.PLAIN, 12));
        heroSub.setForeground(Theme.MUTED);
        text.add(heroTitle);
        text.add(heroSub);
        hero.add(text, BorderLayout.CENTER);
        hero.add(Theme.chip(user.getRoleName() + " · 在线", Theme.CYAN,
                new Color(0x39C5CF1F, true)), BorderLayout.EAST);

        cardHost.setBackground(Theme.BG);
        JPanel content = new JPanel(new BorderLayout(0, 0));
        content.setBackground(Theme.BG);
        content.add(hero, BorderLayout.NORTH);
        content.add(cardHost, BorderLayout.CENTER);
        add(content, BorderLayout.CENTER);

        /* 所有页面注册完毕后再按“屏幕可用区域”限幅居中，避免窗口超出屏幕 */
        SwingUtilities.invokeLater(() -> SwingUtil.center(this));
    }

    /**
     * 注册一个页面（追加到导航末尾）。
     * @param title    页面名（侧边栏与页头显示）
     * @param subtitle 页头副标题
     * @param icon     导航图标
     * @param page     页面组件
     */
    protected void addPage(String title, String subtitle, Theme.IconKind icon, JComponent page) {
        pages.add(new Page(title, subtitle, icon, page));
        cardHost.add(page, title);
        sidebar.addItem(title, icon);
    }

    /** 切换到指定页（供侧边栏回调与截图工具使用） */
    public void selectPage(int index) {
        if (index < 0 || index >= pages.size()) return;
        Page p = pages.get(index);
        cards.show(cardHost, p.title);
        sidebar.setSelected(index);
        heroTitle.setText(p.title);
        heroSub.setText(p.subtitle);
        /* 让新页面立即布局，图表等延迟渲染的组件可正确显示 */
        p.component.revalidate();
        p.component.repaint();
        /* 切换后让页面主体获得焦点，键盘操作（表格翻页等）立即可用 */
        p.component.requestFocusInWindow();
    }

    public int pageCount() {
        return pages.size();
    }

    /** 退出登录：记录日志，关闭主界面并回到登录窗口 */
    protected void logout() {
        if (!SwingUtil.confirm(this, "确定要退出登录吗？")) {
            return;
        }
        LogUtil.log(user.getUsername(), "退出登录", user.getRoleName() + "退出系统");
        dispose();
        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}
