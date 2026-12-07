package com.ssms.ui;

import com.ssms.model.User;
import com.ssms.service.LoginService;
import com.ssms.ui.admin.AdminMainFrame;
import com.ssms.ui.student.StudentMainFrame;
import com.ssms.ui.teacher.TeacherMainFrame;
import com.ssms.ui.theme.RoundedPanel;
import com.ssms.ui.theme.Theme;
import com.ssms.util.DbGuard;
import com.ssms.util.LogUtil;
import com.ssms.util.SwingUtil;

import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;

/**
 * 登录窗口：左侧品牌区（渐变背景 + 点阵 + 模拟终端）+ 右侧登录表单卡片。
 * 点击演示账号芯片可快速填充登录名。
 */
public class LoginFrame extends JFrame {

    private final JTextField userField = new JTextField(16);
    private final JPasswordField pwdField = new JPasswordField(16);
    private final LoginService loginService = new LoginService();
    /** 回车默认按钮（在 buildForm 中赋值） */
    private JButton defaultBtn;
    /** 登录进行中标记：防止连点重复登录 */
    private boolean loggingIn;

    public LoginFrame() {
        setTitle("学生成绩管理系统 - 登录");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1080, 640);
        setResizable(false);
        SwingUtil.center(this);

        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(Theme.BG);
        root.add(buildBrand(), BorderLayout.WEST);
        root.add(buildForm(), BorderLayout.CENTER);
        add(root);
        getRootPane().setDefaultButton(defaultBtn);
    }

    /* ============================ 左侧品牌区 ============================ */

    private JComponent buildBrand() {
        JPanel brand = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), h = getHeight();
                /* 三段式渐变背景 */
                g2.setPaint(new GradientPaint(0, 0, Theme.GRAD_1, w * 0.6f, h * 0.5f, Theme.GRAD_2));
                g2.fillRect(0, 0, w, h);
                g2.setPaint(new GradientPaint(w * 0.4f, h * 0.4f, Theme.GRAD_2, w, h, Theme.GRAD_3));
                g2.fillRect(0, (int) (h * 0.4), w, h);
                /* 点阵装饰 */
                g2.setColor(new Color(255, 255, 255, 14));
                for (int x = 28; x < w; x += 26) {
                    for (int y = 28; y < h; y += 26) {
                        g2.fillOval(x, y, 2, 2);
                    }
                }
                /* 右上光斑 */
                g2.setColor(new Color(0x58A6FF26, true));
                g2.fillOval(w - 180, -60, 300, 300);
                g2.setColor(new Color(0xBC8CFF1F, true));
                g2.fillOval(-90, h - 160, 260, 260);
                g2.dispose();
            }
        };
        brand.setLayout(null);
        brand.setPreferredSize(new Dimension(600, 0));

        /* Logo + 系统名 */
        JLabel logo = new JLabel("成", SwingConstants.CENTER) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, Theme.ACCENT_HL, getWidth(),
                        getHeight(), Theme.PURPLE));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 20, 20);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        logo.setForeground(Color.WHITE);
        logo.setFont(new Font("微软雅黑", Font.BOLD, 30));
        logo.setBounds(56, 64, 64, 64);
        brand.add(logo);

        JLabel sys = new JLabel("学生成绩管理系统");
        sys.setForeground(Color.WHITE);
        sys.setFont(new Font("微软雅黑", Font.BOLD, 34));
        sys.setBounds(56, 150, 480, 44);
        brand.add(sys);

        JLabel en = new JLabel("Student  Score  Management  System");
        en.setForeground(new Color(0x9DB1D6));
        en.setFont(new Font("Consolas", Font.PLAIN, 14));
        en.setBounds(56, 196, 480, 22);
        brand.add(en);

        /* 技术栈芯片 */
        String[] tags = {"Java Swing", "JDBC", "MySQL 8", "FlatLaf", "JFreeChart", "POI"};
        int cx = 56;
        for (String t : tags) {
            JComponent chip = Theme.chip(t, new Color(0xB9C8E8), new Color(0x233252));
            Dimension d = chip.getPreferredSize();
            chip.setBounds(cx, 238, d.width, d.height);
            brand.add(chip);
            cx += d.width + 10;
        }

        /* 模拟终端卡片 */
        RoundedPanel terminal = new RoundedPanel(new Color(0x0A0E16), 14,
                new Color(0x30363D));
        terminal.setLayout(new BorderLayout());
        terminal.setBounds(56, 300, 488, 218);
        JPanel tbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8)) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
            }
        };
        tbar.setOpaque(false);
        for (Color c : new Color[]{new Color(0xFF5F56), new Color(0xFFBD2E),
                new Color(0x27C93F)}) {
            JPanel dot = new JPanel() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(getBackground());
                    g2.fillOval(0, 0, 12, 12);
                    g2.dispose();
                }
            };
            dot.setBackground(c);
            dot.setOpaque(false);
            dot.setPreferredSize(new Dimension(12, 12));
            tbar.add(dot);
        }
        JLabel tname = new JLabel("ssms-console");
        tname.setForeground(Theme.MUTED);
        tname.setFont(new Font("Consolas", Font.PLAIN, 12));
        tbar.add(tname);
        terminal.add(tbar, BorderLayout.NORTH);

        JTextArea term = new JTextArea(
                "C:\\ssms> java -jar ssms.jar\n"
              + "[ssms] FlatLaf dark theme ................. OK\n"
              + "[ssms] MySQL 8 @ localhost:3306/ssms ...... OK\n"
              + "[ssms] tables: user class student teacher\n"
              + "        course sc score score_log ..... 8/8\n"
              + "[ssms] SHA-256 password hashing ........... ON\n"
              + "ssms> login --role admin\n"
              + "ssms> _");
        term.setEditable(false);
        term.setFocusable(false);
        term.setBackground(new Color(0x0A0E16));
        term.setForeground(new Color(0x9DB1D6));
        term.setFont(new Font("Consolas", Font.PLAIN, 14));
        term.setBorder(BorderFactory.createEmptyBorder(10, 14, 12, 14));
        terminal.add(term, BorderLayout.CENTER);
        brand.add(terminal);

        /* 底部说明 */
        JLabel foot = new JLabel("学生成绩管理系统 · Java 桌面应用（Swing + JDBC + MySQL）");
        foot.setForeground(new Color(0x6E7E9E));
        foot.setFont(new Font("微软雅黑", Font.PLAIN, 12));
        foot.setBounds(56, 560, 480, 20);
        brand.add(foot);
        return brand;
    }

    /* ============================ 右侧表单 ============================ */

    private JComponent buildForm() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Theme.BG);

        RoundedPanel card = new RoundedPanel(Theme.PANEL, 18, Theme.BORDER);
        card.setLayout(new GridBagLayout());
        card.setPreferredSize(new Dimension(400, 460));

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = 0; gc.insets = new Insets(4, 34, 4, 34);
        gc.fill = GridBagConstraints.HORIZONTAL;

        JLabel hello = new JLabel("欢迎回来");
        hello.setFont(new Font("微软雅黑", Font.BOLD, 24));
        hello.setForeground(Theme.TEXT);
        card.add(hello, gc);
        gc.gridy++;
        JLabel sub = new JLabel("请输入账号与密码登录系统");
        sub.setFont(Theme.FONT);
        sub.setForeground(Theme.MUTED);
        card.add(sub, gc);

        gc.gridy++;
        gc.insets = new Insets(22, 34, 4, 34);
        card.add(fieldLabel("登录名"), gc);
        gc.gridy++;
        gc.insets = new Insets(4, 34, 4, 34);
        styleField(userField);
        card.add(userField, gc);

        gc.gridy++;
        gc.insets = new Insets(14, 34, 4, 34);
        card.add(fieldLabel("密码"), gc);
        gc.gridy++;
        gc.insets = new Insets(4, 34, 4, 34);
        styleField(pwdField);
        card.add(pwdField, gc);

        JButton loginBtn = new JButton("登  录");
        Theme.primary(loginBtn);
        loginBtn.setFont(new Font("微软雅黑", Font.BOLD, 16));
        loginBtn.setPreferredSize(new Dimension(0, 46));
        gc.gridy++;
        gc.insets = new Insets(26, 34, 4, 34);
        card.add(loginBtn, gc);

        JButton resetBtn = new JButton("重置输入");
        Theme.ghost(resetBtn);
        gc.gridy++;
        gc.insets = new Insets(10, 34, 4, 34);
        card.add(resetBtn, gc);

        /* 演示账号芯片：点击自动填充 */
        gc.gridy++;
        gc.insets = new Insets(20, 34, 4, 34);
        JPanel demo = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        demo.setOpaque(false);
        demo.add(new JLabel() {
            { setText("演示账号"); setFont(new Font("微软雅黑", Font.PLAIN, 12));
              setForeground(Theme.MUTED); }
        });
        demoCard("admin", demo);
        demoCard("T001", demo);
        demoCard("2022010101", demo);
        card.add(demo, gc);

        form.add(card);
        loginBtn.addActionListener(e -> doLogin());
        resetBtn.addActionListener(e -> {
            userField.setText("");
            pwdField.setText("");
            userField.requestFocus();
        });
        defaultBtn = loginBtn;
        return form;
    }

    private JLabel fieldLabel(String text) {
        JLabel lb = new JLabel(text);
        lb.setFont(new Font("微软雅黑", Font.BOLD, 13));
        lb.setForeground(Theme.TEXT);
        return lb;
    }

    private void styleField(JTextField f) {
        f.setFont(new Font("微软雅黑", Font.PLAIN, 15));
        f.putClientProperty("FlatLaf.style",
                "arc: 12; background: #0D1117; foreground: #E6EDF3;"
              + " borderColor: #30363D; borderWidth: 1; focusColor: #1F6FEB;"
              + " placeholderForeground: #6E7681; minimumWidth: 0");
        f.setPreferredSize(new Dimension(0, 44));
    }

    private void demoCard(String name, JPanel target) {
        JComponent chip = Theme.chip(name, Theme.ACCENT_HL, new Color(0x1F6FEB33, true));
        chip.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                userField.setText(name);
                pwdField.setText("");
                pwdField.requestFocus();
            }
        });
        chip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        target.add(chip);
    }

    /* ============================ 登录逻辑 ============================ */

    /** 执行登录：成功后按角色跳转主界面并关闭本窗口 */
    private void doLogin() {
        if (loggingIn) {
            return;                       // 防止连点造成重复登录 / 重复开窗
        }
        String username = userField.getText().trim();
        String password = new String(pwdField.getPassword());
        if (username.isEmpty() && password.isEmpty()) {
            SwingUtil.info(this, "请输入登录名与密码。\n\n演示账号可点击下方芯片一键填充。");
            userField.requestFocusInWindow();
            return;
        }
        loggingIn = true;
        if (defaultBtn != null) {
            defaultBtn.setEnabled(false);
            defaultBtn.setText("登录中…");
        }
        try {
            /* 登录前自检数据库：MySQL 未启动 / 表结构过旧时给出引导并可一键修复 */
            if (!DbGuard.ensureReady(this)) {
                return;
            }
            String error = loginService.login(username, password);
            if (error != null) {
                SwingUtil.error(this, error);
                LogUtil.log(username, "登录失败", error);
                return;
            }
            User user = loginService.getUser(username);
            JFrame main;
            switch (user.getRole()) {
                case User.ROLE_ADMIN:
                    main = new AdminMainFrame(user);
                    break;
                case User.ROLE_TEACHER:
                    main = new TeacherMainFrame(user);
                    break;
                default:
                    main = new StudentMainFrame(user);
            }
            main.setVisible(true);
            dispose();
        } catch (SQLException ex) {
            /* 数据库类异常：给出可操作的修复建议，而不是让事件线程静默吞掉 */
            SwingUtil.showException(this, "登录", ex);
        } catch (Throwable ex) {
            SwingUtil.showException(this, "打开主界面", ex);
            ex.printStackTrace();
        } finally {
            loggingIn = false;
            if (defaultBtn != null) {
                defaultBtn.setEnabled(true);
                defaultBtn.setText("登  录");
            }
        }
    }
}
