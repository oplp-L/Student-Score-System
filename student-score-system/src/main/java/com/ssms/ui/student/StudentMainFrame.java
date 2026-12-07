package com.ssms.ui.student;

import com.ssms.dao.CourseDao;
import com.ssms.model.Course;
import com.ssms.model.Score;
import com.ssms.model.Sc;
import com.ssms.model.Student;
import com.ssms.model.User;
import com.ssms.service.StudentService;
import com.ssms.ui.BaseMainFrame;
import com.ssms.ui.theme.Theme;
import com.ssms.util.ChartUtil;
import com.ssms.util.LogUtil;
import com.ssms.util.GPACalUtil;
import com.ssms.util.SwingUtil;
import org.jfree.chart.JFreeChart;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/**
 * 学生端主界面 v2.0（四个页签）：
 * ① 成绩查询：学期 / 课程 / 考试类型筛选，平时 / 期末 / 总评 / 班级名次，
 *    学业预警卡片，不及格提醒
 * ② 成绩分析：学期趋势折线图、各科雷达图、各科柱状图、学期汇总表
 * ③ 我的选课：本学期可选课程与已选课程，支持选课 / 退课
 * ④ 个人成绩单：打印样式的成绩单，支持导出 Excel 与打印
 */
public class StudentMainFrame extends BaseMainFrame {

    private final StudentService service = new StudentService();
    private final CourseDao courseDao = new CourseDao();
    private final int studentId;
    private final Student me;

    /* --- 成绩查询页 --- */
    private JComboBox<String> termBox = new JComboBox<>();
    private JComboBox<Course> courseBox = new JComboBox<>();
    private JComboBox<String> examBox = new JComboBox<>(new String[]{"全部类型", "期末", "补考", "重修"});
    private JTable scoreTable;
    private JLabel statLabel;
    private JPanel warningCard;
    private JLabel warningLabel;
    private JTextArea failedArea;

    /* --- 选课页 --- */
    private final JComboBox<String> selTermBox = new JComboBox<>();
    private DefaultTableModel selModel;
    private DefaultTableModel chosenModel;
    private JTable selTable;
    private JTable chosenTable;
    private JButton pickBtn;
    private final com.ssms.dao.ScDao scDao = new com.ssms.dao.ScDao();

    public StudentMainFrame(User user) throws SQLException {
        super(user, "学生端", 1200, 760);

        String studentNo = user.getRefNo() != null ? user.getRefNo() : user.getUsername();
        me = service.findMe(studentNo);
        if (me == null) {
            throw new SQLException("账号 " + user.getUsername() + " 未关联学生档案");
        }
        studentId = me.getId();

        addPage("成绩查询", "按学期 / 课程 / 考试类型筛选，总评与班级名次实时计算，学业状态一目了然",
                Theme.IconKind.QUERY, buildQueryPanel());
        addPage("成绩分析", "学期趋势、各科成绩雷达图与柱状图、学期汇总",
                Theme.IconKind.CHART, buildAnalysisPanel());
        addPage("我的选课", "本学期可选课程与已选课程，支持自主选课 / 退课",
                Theme.IconKind.BOOK, buildSelectionPanel());
        addPage("个人成绩单", "打印样式的成绩单，可导出 Excel 或直接打印",
                Theme.IconKind.DOC, buildTranscriptPanel());
        selectPage(0);
    }

    /** 通过 refNo 查 student.id；查不到抛异常 */
    private int sid() throws SQLException {
        return studentId;
    }

    /* ============================ 页签一：成绩查询 ============================ */

    private JPanel buildQueryPanel() throws SQLException {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        /* 顶部：学业预警卡片 + 筛选栏（两者都要在 NORTH，不能占用 CENTER，
           否则会被下面的表格覆盖 —— 这是早期版本的显示 bug，已修复） */
        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);

        warningCard = new JPanel(new BorderLayout(10, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        warningCard.setOpaque(false);
        warningCard.setPreferredSize(new Dimension(0, 46));
        warningLabel = new JLabel(" ", SwingConstants.LEFT);
        warningLabel.setFont(new Font("微软雅黑", Font.BOLD, 13));
        warningCard.add(warningLabel, BorderLayout.CENTER);
        top.add(warningCard, BorderLayout.NORTH);

        /* 筛选区 */
        JPanel filter = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        filter.setOpaque(false);
        filter.add(label("学期："));
        termBox.addItem("全部学期");
        for (String t : service.myTerms(sid())) termBox.addItem(t);
        termBox.setFont(SwingUtil.FONT);
        filter.add(termBox);
        filter.add(label("课程："));
        courseBox.addItem(null);
        for (Course c : service.myCourses(sid())) courseBox.addItem(c);
        setCourseRenderer(courseBox);
        filter.add(courseBox);
        filter.add(label("考试类型："));
        examBox.setFont(SwingUtil.FONT);
        filter.add(examBox);
        filter.add(SwingUtil.button("重 置", e -> {
            termBox.setSelectedIndex(0);
            courseBox.setSelectedIndex(0);
            examBox.setSelectedIndex(0);
            refreshScores();
        }));
        top.add(filter, BorderLayout.CENTER);
        panel.add(top, BorderLayout.NORTH);

        /* 成绩表格：增加考试类型 / 平时 / 期末 / 总评 / 班名次列 */
        String[] columns = {"学期", "课程编号", "课程名称", "考试类型",
                "平时", "期末", "总评", "班名次", "学分", "绩点", "任课教师"};
        DefaultTableModel model = new DefaultTableModel(columns, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        scoreTable = new JTable(model);
        scoreTable.setRowHeight(30);
        scoreTable.setFillsViewportHeight(true);
        scoreTable.setFont(SwingUtil.FONT);
        scoreTable.setShowGrid(false);
        scoreTable.setIntercellSpacing(new Dimension(0, 0));
        scoreTable.getTableHeader().setFont(SwingUtil.FONT.deriveFont(Font.BOLD));
        scoreTable.setDefaultRenderer(Object.class, new ScoreCellRenderer());
        panel.add(new JScrollPane(scoreTable), BorderLayout.CENTER);

        /* 概览 + 不及格提醒 */
        JPanel south = new JPanel(new BorderLayout(8, 6));
        statLabel = new JLabel(" ", SwingConstants.CENTER);
        statLabel.setFont(new Font("微软雅黑", Font.BOLD, 14));
        statLabel.setForeground(Theme.TEXT);
        statLabel.setOpaque(true);
        statLabel.setBackground(Theme.PANEL);
        statLabel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(10, 8, 10, 8)));
        south.add(statLabel, BorderLayout.NORTH);

        failedArea = new JTextArea(4, 40);
        failedArea.setEditable(false);
        failedArea.setFont(new Font("微软雅黑", Font.PLAIN, 13));
        failedArea.setBackground(Theme.PANEL_2);
        failedArea.setForeground(Theme.TEXT);
        failedArea.setCaretColor(Theme.TEXT);
        failedArea.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                "不及格课程提醒（补考通过后自动消除）",
                javax.swing.border.TitledBorder.DEFAULT_JUSTIFICATION,
                javax.swing.border.TitledBorder.TOP,
                new Font("微软雅黑", Font.BOLD, 13), Theme.MUTED));
        south.add(new JScrollPane(failedArea), BorderLayout.CENTER);
        panel.add(south, BorderLayout.SOUTH);

        termBox.addActionListener(e -> refreshScores());
        courseBox.addActionListener(e -> refreshScores());
        examBox.addActionListener(e -> refreshScores());
        refreshScores();
        refreshWarning();
        return panel;
    }

    private JLabel label(String text) {
        JLabel lb = new JLabel(text);
        lb.setFont(SwingUtil.FONT);
        return lb;
    }

    private static void setCourseRenderer(JComboBox<Course> box) {
        box.setFont(SwingUtil.FONT);
        box.setRenderer((list, value, index, sel, foc) -> {
            JLabel lb = new JLabel(value == null ? "全部课程"
                    : value.getName() + "（" + value.getCourseNo() + "）");
            lb.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
            lb.setFont(SwingUtil.FONT);
            return lb;
        });
    }

    /** 按当前筛选条件刷新成绩表、概览与提醒 */
    private void refreshScores() {
        try {
            String term = termBox.getSelectedIndex() == 0 ? null : (String) termBox.getSelectedItem();
            Course course = (Course) courseBox.getSelectedItem();
            String examType = examBox.getSelectedIndex() == 0 ? null : (String) examBox.getSelectedItem();
            List<Score> list = service.myScores(sid(), term,
                    course == null ? null : course.getId(), examType);

            DefaultTableModel m = (DefaultTableModel) scoreTable.getModel();
            m.setRowCount(0);
            for (Score sc : list) {
                String gp = sc.getTotal() == null ? "-"
                        : String.valueOf(GPACalUtil.toGradePoint(sc.getTotal().doubleValue()));
                m.addRow(new Object[]{
                        sc.getTerm(), sc.getCourseNo(), sc.getCourseName(),
                        sc.getExamType(),
                        sc.getRegular() == null ? "未录入" : sc.getRegular().toPlainString(),
                        sc.getFinalScore() == null ? "未录入" : sc.getFinalScore().toPlainString(),
                        sc.getTotal() == null ? "未录入" : sc.getTotal().toPlainString(),
                        "期末".equals(sc.getExamType()) && sc.getClassRank() != null
                                ? "第 " + sc.getClassRank() + " 名" : "-",
                        sc.getCredit(), gp,
                        sc.getTeacherName() == null ? "-" : sc.getTeacherName()});
            }

            StudentService.Summary s = service.summary(sid(),
                    termBox.getSelectedIndex() == 0 ? null : (String) termBox.getSelectedItem());
            String rankText = s.rank > 0 ? "班级第 " + s.rank + " 名 / 共 " + s.total + " 人"
                    : "暂无排名数据";
            statLabel.setText(String.format(
                    "共 %d 条成绩　　平均总评：%.1f　　绩点(GPA)：%.2f　　已修学分：%.1f　　%s",
                    list.size(), s.average, s.gpa, s.credits, rankText));

            /* 不及格提醒（补考通过后自动消除） */
            List<Score> failed = service.myFailedCourses(sid());
            if (failed.isEmpty()) {
                failedArea.setText("恭喜，目前没有不及格课程，请继续保持！");
            } else {
                StringBuilder sb = new StringBuilder("共有 " + failed.size()
                        + " 门课程尚未通过，请及时参加补考或重修：\n");
                for (Score f : failed) {
                    sb.append(String.format("　· [%s] %s（%s 学分）：总评 %s 分%n",
                            f.getTerm(), f.getCourseName(), f.getCredit(),
                            f.getTotal().toPlainString()));
                }
                failedArea.setText(sb.toString());
            }
        } catch (SQLException e) {
            SwingUtil.error(this, "查询成绩失败：" + e.getMessage());
        }
    }

    /** 刷新学业预警卡片（红色 / 黄色 / 绿色三态） */
    private void refreshWarning() {
        try {
            StudentService.Warning w = service.myWarning(sid());
            Color bg, fg;
            String tip;
            if ("红色预警".equals(w.level)) {
                bg = new Color(0x3A1719); fg = Theme.RED;
                tip = "红色预警：已有 " + w.failedCount + " 门课程未通过（补考通过后不计）——"
                        + "请尽快完成补考或重修，避免影响毕业审核";
            } else if ("学业提示".equals(w.level)) {
                bg = new Color(0x3B2E13); fg = Theme.ORANGE;
                tip = "学业提示：有 1 门课程未通过（" + w.failed.get(0).getCourseName()
                        + "）——请参加下一轮补考";
            } else {
                bg = new Color(0x14301C); fg = Theme.GREEN;
                tip = "学业状态良好：所有课程均已通过，继续保持！";
            }
            warningCard.setBackground(bg);
            warningLabel.setForeground(fg);
            warningLabel.setText(tip);
        } catch (SQLException e) {
            warningLabel.setText("学业状态加载失败：" + e.getMessage());
        }
    }

    /** 成绩单元格：全部居中，不及格总评红字加粗 */
    private static class ScoreCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                      boolean foc, int row, int col) {
            Component comp = super.getTableCellRendererComponent(t, v, sel, foc, row, col);
            setHorizontalAlignment(CENTER);
            boolean failed = col == 6 && v != null
                    && !"未录入".equals(v.toString()) && !"-".equals(v.toString());
            if (failed) {
                try {
                    failed = Double.parseDouble(v.toString()) < 60;
                } catch (NumberFormatException e) {
                    failed = false;
                }
            }
            comp.setForeground(sel ? t.getSelectionForeground()
                    : failed ? new Color(0xF85149) : t.getForeground());
            comp.setFont(comp.getFont().deriveFont(failed ? Font.BOLD : Font.PLAIN));
            return comp;
        }
    }

    /* ============================ 页签二：成绩分析 ============================ */

    private JPanel buildAnalysisPanel() throws SQLException {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        Map<String, Double> trend = service.myTermTrend(sid());
        String latestTerm = null;
        for (String t : service.myTerms(sid())) { latestTerm = t; break; }
        Map<String, Double> courseScores = latestTerm == null
                ? new java.util.LinkedHashMap<>() : service.courseScoresOfTerm(sid(), latestTerm);

        JPanel charts = new JPanel(new GridLayout(2, 2, 8, 8));
        charts.add(ChartUtil.wrap(ChartUtil.trendLineChart(trend, "各学期平均分趋势")));
        charts.add(ChartUtil.wrap(ChartUtil.radarChart(courseScores,
                latestTerm == null ? "各科成绩雷达图（暂无数据）"
                        : latestTerm + " 学期各科能力雷达图")));
        charts.add(ChartUtil.wrap(ChartUtil.courseScoreBarChart(courseScores,
                latestTerm == null ? "各科成绩柱状图（暂无数据）"
                        : latestTerm + " 学期各科成绩（含及格线）")));
        charts.add(ChartUtil.wrap(ChartUtil.comparisonBarChart(courseScores,
                latestTerm == null ? "各科成绩横向对比（暂无数据）"
                        : latestTerm + " 学期各科成绩对比", "课程")));
        panel.add(charts, BorderLayout.CENTER);

        /* 学期汇总表 */
        String[] cols = {"学期", "平均分", "绩点(GPA)", "已修学分", "班级排名"};
        DefaultTableModel model = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        List<String> terms = new java.util.ArrayList<>(trend.keySet());
        for (int i = terms.size() - 1; i >= 0; i--) {
            String term = terms.get(i);
            StudentService.Summary s = service.summary(sid(), term);
            model.addRow(new Object[]{term, trend.get(term), String.format("%.2f", s.gpa),
                    s.credits, s.rank > 0 ? ("第 " + s.rank + " / " + s.total + " 名") : "-"});
        }
        JTable table = new JTable(model);
        table.setRowHeight(28);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setBackground(Theme.PANEL_2);
        table.setForeground(Theme.TEXT);
        JScrollPane sp = new JScrollPane(table);
        sp.setPreferredSize(new Dimension(900, 110));
        panel.add(sp, BorderLayout.SOUTH);
        return panel;
    }

    /* ============================ 页签三：我的选课 ============================ */

    private JPanel buildSelectionPanel() throws SQLException {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        top.setOpaque(false);
        top.add(label("选课学期："));
        for (String t : courseDao.allTerms()) selTermBox.addItem(t);
        selTermBox.setFont(SwingUtil.FONT);
        top.add(selTermBox);
        pickBtn = SwingUtil.button("选 课", e -> doPick());
        Theme.primary(pickBtn);
        top.add(pickBtn);
        top.add(SwingUtil.button("退 课", e -> doDrop()));
        top.add(label("（已有成绩的课程不可退课）"));
        panel.add(top, BorderLayout.NORTH);

        JPanel body = new JPanel(new GridLayout(1, 2, 10, 10));
        body.setOpaque(false);

        /* 左：本学期可选课程（首列复选框） */
        JPanel left = new JPanel(new BorderLayout(0, 4));
        left.setOpaque(false);
        left.add(sectionTitle("本学期可选课程（勾选后点“选课”）"), BorderLayout.NORTH);
        selModel = new DefaultTableModel(
                new String[]{"选", "课程编号", "课程名称", "学分", "性质", "学时", "任课教师"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return c == 0; }
            @Override public Class<?> getColumnClass(int c) {
                return c == 0 ? Boolean.class : Object.class;
            }
        };
        selTable = new JTable(selModel);
        styleSelTable(selTable);
        left.add(new JScrollPane(selTable), BorderLayout.CENTER);

        /* 右：已选课程 */
        JPanel right = new JPanel(new BorderLayout(0, 4));
        right.setOpaque(false);
        right.add(sectionTitle("已选课程（选中后点“退课”）"), BorderLayout.NORTH);
        chosenModel = new DefaultTableModel(
                new String[]{"课程编号", "课程名称", "学分", "任课教师", "总评"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        chosenTable = new JTable(chosenModel);
        styleSelTable(chosenTable);
        right.add(new JScrollPane(chosenTable), BorderLayout.CENTER);

        body.add(left);
        body.add(right);
        panel.add(body, BorderLayout.CENTER);

        selTermBox.addActionListener(e -> reloadSelection());
        reloadSelection();
        return panel;
    }

    private JLabel sectionTitle(String text) {
        JLabel lb = label(text);
        lb.setForeground(Theme.TEXT);
        lb.setBorder(BorderFactory.createEmptyBorder(0, 4, 2, 0));
        return lb;
    }

    private void styleSelTable(JTable t) {
        t.setFont(SwingUtil.FONT);
        t.setRowHeight(30);
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.setFillsViewportHeight(true);
        t.getTableHeader().setFont(SwingUtil.FONT.deriveFont(Font.BOLD));
    }

    /** 刷新选课页两侧表格 */
    private void reloadSelection() {
        String term = (String) selTermBox.getSelectedItem();
        if (term == null) {
            return;
        }
        try {
            selModel.setRowCount(0);
            for (Course c : service.selectableCourses(sid(), term)) {
                selModel.addRow(new Object[]{Boolean.FALSE, c.getCourseNo(), c.getName(),
                        c.getCredit(), c.getType(), c.getHours(),
                        c.getTeacherName() == null ? "-" : c.getTeacherName()});
            }
            chosenModel.setRowCount(0);
            for (Sc sc : service.mySelections(sid())) {
                if (term.equals(sc.getTerm())) {
                    chosenModel.addRow(new Object[]{sc.getCourseNo(), sc.getCourseName(),
                            sc.getCredit(),
                            sc.getTeacherName() == null ? "-" : sc.getTeacherName(),
                            sc.getScore() == null ? "未录入" : sc.getScore().toPlainString()});
                }
            }
            SwingUtil.fitColumns(selTable, new int[]{60, 130, 260, 80, 90, 80, 140});
            SwingUtil.fitColumns(chosenTable, new int[]{130, 260, 80, 140, 100});
        } catch (SQLException e) {
            SwingUtil.showException(this, "加载选课数据", e);
        }
    }

    /** 选课：先停表编辑，再逐行提交勾选项 */
    private void doPick() {
        if (selTable.isEditing()) {
            selTable.getCellEditor().stopCellEditing();
        }
        String term = (String) selTermBox.getSelectedItem();
        if (term == null) {
            return;
        }
        pickBtn.setEnabled(false);
        try {
            int picked = 0;
            for (int r = 0; r < selModel.getRowCount(); r++) {
                if (!Boolean.TRUE.equals(selModel.getValueAt(r, 0))) {
                    continue;
                }
                Course c = findCourseByNo(String.valueOf(selModel.getValueAt(r, 1)));
                if (c != null && !scDao.exists(sid(), c.getId(), term)) {
                    scDao.insert(sid(), c.getId(), term);
                    picked++;
                }
            }
            if (picked == 0) {
                SwingUtil.info(this, "请先勾选要选的课程");
                return;
            }
            LogUtil.log(user.getUsername(), "选课", term + " 共选 " + picked + " 门课程");
            SwingUtil.info(this, "选课成功，共选 " + picked + " 门课程");
            reloadSelection();
        } catch (SQLException e) {
            SwingUtil.showException(this, "选课", e);
        } finally {
            pickBtn.setEnabled(true);
        }
    }

    /** 退课：右侧表格选中一行后提交 */
    private void doDrop() {
        int row = chosenTable.getSelectedRow();
        if (row < 0) {
            SwingUtil.info(this, "请先在右侧“已选课程”表格中选中要退的课程");
            return;
        }
        String term = (String) selTermBox.getSelectedItem();
        String courseNo = String.valueOf(chosenModel.getValueAt(row, 0));
        String courseName = String.valueOf(chosenModel.getValueAt(row, 1));
        if (!SwingUtil.confirm(this, "确定退选课程「" + courseName + "」吗？")) {
            return;
        }
        try {
            Course c = findCourseByNo(courseNo);
            if (c == null) {
                return;
            }
            if (scDao.deleteIfNoScore(sid(), c.getId(), term)) {
                LogUtil.log(user.getUsername(), "退课", courseName + "（" + term + "）");
                SwingUtil.info(this, "退课成功");
                reloadSelection();
            } else {
                SwingUtil.error(this, "该课程已有成绩记录，不可退课。\n如确需退课，请先联系任课教师删除成绩。");
            }
        } catch (SQLException e) {
            SwingUtil.showException(this, "退课", e);
        }
    }

    private Course findCourseByNo(String courseNo) throws SQLException {
        for (Course c : courseDao.findAll()) {
            if (c.getCourseNo().equals(courseNo)) {
                return c;
            }
        }
        return null;
    }

    /* ============================ 页签四：个人成绩单 ============================ */

    private JPanel buildTranscriptPanel() throws SQLException {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        /* 成绩单表头（学生信息） */
        JPanel head = new JPanel(new GridLayout(2, 1, 0, 6));
        head.setOpaque(false);
        JLabel line1 = new JLabel("学生个人成绩单", SwingConstants.CENTER);
        line1.setFont(new Font("微软雅黑", Font.BOLD, 20));
        line1.setForeground(Theme.ACCENT_HL);
        JLabel line2 = new JLabel("学号：" + me.getStudentNo() + "　　姓名：" + me.getName()
                + "　　班级：" + me.getClassName() + "　　专业：" + me.getMajor()
                + "　　学籍状态：" + me.getStatus(), SwingConstants.CENTER);
        line2.setFont(new Font("微软雅黑", Font.PLAIN, 13));
        line2.setForeground(Theme.MUTED);
        head.add(line1);
        head.add(line2);
        panel.add(head, BorderLayout.NORTH);

        /* 成绩明细表 */
        String[] cols = {"学期", "课程编号", "课程名称", "课程性质", "学分",
                "平时", "期末", "总评", "绩点"};
        DefaultTableModel model = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        Map<String, List<Score>> transcript = service.transcript(sid());
        double totalCredits = 0, gpaSum = 0;
        int gpaCount = 0;
        for (Map.Entry<String, List<Score>> e : transcript.entrySet()) {
            for (Score sc : e.getValue()) {
                String gp = sc.getTotal() == null ? "-"
                        : String.valueOf(GPACalUtil.toGradePoint(sc.getTotal().doubleValue()));
                model.addRow(new Object[]{sc.getTerm(), sc.getCourseNo(), sc.getCourseName(),
                        sc.getCourseNo() == null ? "" : typeOf(sc.getCourseId()),
                        sc.getCredit(),
                        sc.getRegular() == null ? "-" : sc.getRegular().toPlainString(),
                        sc.getFinalScore() == null ? "-" : sc.getFinalScore().toPlainString(),
                        sc.getTotal() == null ? "-" : sc.getTotal().toPlainString(), gp});
                if (sc.getTotal() != null && sc.getCredit() != null) {
                    totalCredits += sc.getCredit().doubleValue();
                    gpaSum += GPACalUtil.toGradePoint(sc.getTotal().doubleValue())
                            * sc.getCredit().doubleValue();
                    gpaCount += sc.getCredit().doubleValue();
                }
            }
        }
        JTable table = new JTable(model);
        table.setRowHeight(28);
        table.setFillsViewportHeight(true);
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                          boolean foc, int row, int col) {
                Component comp = super.getTableCellRendererComponent(t, v, sel, foc, row, col);
                setHorizontalAlignment(CENTER);
                return comp;
            }
        });
        panel.add(new JScrollPane(table), BorderLayout.CENTER);

        /* 底部汇总 + 操作按钮 */
        JPanel south = new JPanel(new BorderLayout(0, 8));
        double gpa = gpaCount == 0 ? 0
                : com.ssms.util.GPACalUtil.weightedGPA(
                        new double[]{gpaSum / Math.max(gpaCount, 1e-9)}, new double[]{1});
        JLabel sum = new JLabel(String.format(
                "已修课程 %d 门　　总学分 %.1f　　加权平均绩点 %.2f",
                model.getRowCount(), totalCredits, gpa), SwingConstants.CENTER);
        sum.setFont(new Font("微软雅黑", Font.BOLD, 14));
        sum.setForeground(Theme.TEXT);
        south.add(sum, BorderLayout.NORTH);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 0));
        JButton export = SwingUtil.button("导出 Excel", e -> exportTranscript());
        JButton print = SwingUtil.button("打印成绩单", e -> printTranscript(table));
        Theme.primary(export);
        Theme.ghost(print);
        btns.add(export);
        btns.add(print);
        south.add(btns, BorderLayout.CENTER);
        panel.add(south, BorderLayout.SOUTH);
        return panel;
    }

    /** 课程编号 -> 课程性质 */
    private String typeOf(int courseId) {
        try {
            for (Course c : courseDao.findAll()) {
                if (c.getId() == courseId) return c.getType();
            }
        } catch (SQLException ignore) { }
        return "";
    }

    private void exportTranscript() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("个人成绩单_" + me.getStudentNo() + ".xlsx"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            List<Score> all = service.myScores(sid(), null, null, "期末");
            new com.ssms.service.ExcelUtil().exportScores(all, chooser.getSelectedFile());
            com.ssms.util.LogUtil.log(user.getUsername(), "导出成绩单",
                    chooser.getSelectedFile().getName());
            SwingUtil.info(this, "成绩单已导出到\n" + chooser.getSelectedFile().getAbsolutePath());
        } catch (Exception e) {
            SwingUtil.error(this, "导出失败：" + e.getMessage());
        }
    }

    private void printTranscript(JTable table) {
        try {
            /* JTable 打印只会把页码填进 {0}，这里不用占位符，直接拼好固定文案与打印时间 */
            String time = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(new java.util.Date());
            table.print(JTable.PrintMode.FIT_WIDTH,
                    new java.text.MessageFormat("学生个人成绩单"),
                    new java.text.MessageFormat("打印时间 " + time));
        } catch (java.awt.print.PrinterException e) {
            SwingUtil.error(this, "打印失败：" + e.getMessage());
        }
    }
}
