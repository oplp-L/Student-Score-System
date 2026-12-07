package com.ssms.ui.teacher;

import com.ssms.model.Course;
import com.ssms.model.Score;
import com.ssms.model.Teacher;
import com.ssms.model.User;
import com.ssms.service.TeacherService;
import com.ssms.ui.BaseMainFrame;
import com.ssms.ui.theme.Theme;
import com.ssms.util.ChartUtil;
import com.ssms.util.GPACalUtil;
import com.ssms.util.SwingUtil;
import org.jfree.chart.ChartPanel;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 教师端主界面。
 * <ul>
 *   <li>我的课程：本人讲授的课程，可录入 / 修改成绩、导入导出 Excel、下载模板；</li>
 *   <li>所有课程：全部课程及任课教师，本人课程以蓝色高亮；</li>
 *   <li>成绩查询：按学期 / 课程 / 班级筛选，可导出；</li>
 *   <li>成绩分析：人数、平均分、最高分、最低分、及格率 + 分数段分布 + 班级横向对比。</li>
 * </ul>
 */
public class TeacherMainFrame extends BaseMainFrame {

    private static final Color OWN_BG = new Color(0x1F6FEB3D, true); // 本人课程底色
    private static final Color OWN_FG = com.ssms.ui.theme.Theme.ACCENT_HL; // 本人课程字体
    private static final Color MAIN   = com.ssms.ui.theme.Theme.ACCENT_HL;
    private static final Color GRID   = com.ssms.ui.theme.Theme.BORDER;

    private static final String[] KPI_NAMES = {"人数", "平均分", "最高分", "最低分", "及格率"};

    private final TeacherService service = new TeacherService();
    private final int teacherId;

    private JTable myCourseTable;
    private JTable queryTable;
    private JComboBox<Course> queryCourseBox = new JComboBox<>();
    private JComboBox<String> queryTermBox   = new JComboBox<>();
    private JComboBox<String> queryClassBox  = new JComboBox<>();
    private JComboBox<Course> anaCourseBox   = new JComboBox<>();
    private JComboBox<String> anaClassBox    = new JComboBox<>();
    private com.ssms.ui.theme.StatCard[] kpiCards =
            new com.ssms.ui.theme.StatCard[KPI_NAMES.length];
    private JLabel anaInfo;
    private JPanel chartHost;

    /** 课程编号 -> 课程对象，便于从表格行取回课程 */
    private Map<String, Course> courseIndex = new LinkedHashMap<>();
    /** 最近一次成绩查询的结果（导出用） */
    private List<Score> lastQuery = new ArrayList<>();

    public TeacherMainFrame(User user) throws SQLException {
        super(user, "教师端", 1160, 760);

        /* 通过登录账号关联教师档案 */
        String teacherNo = user.getRefNo() != null ? user.getRefNo() : user.getUsername();
        Teacher me = service.findMe(teacherNo);
        if (me == null) {
            throw new SQLException("账号 " + user.getUsername() + " 未关联教师档案");
        }
        teacherId = me.getId();
        for (Course c : service.allCourses()) {
            courseIndex.put(c.getCourseNo(), c);
        }

        addPage("我的课程", "双击课程进入成绩录入界面，支持批量保存与 Excel 导入导出",
                Theme.IconKind.BOOK, buildMyCoursesPanel());
        addPage("所有课程", "全部课程及任课教师一览，本人讲授课程蓝色高亮",
                Theme.IconKind.TABLE, buildAllCoursesPanel());
        addPage("成绩查询", "按学期 / 课程 / 班级三个条件组合查询成绩",
                Theme.IconKind.QUERY, buildQueryPanel());
        addPage("成绩分析", "人数、平均分、及格率等指标与分数段分布、班级对比图表",
                Theme.IconKind.CHART, buildAnalysisPanel());
        selectPage(0);
    }

    /* ============================ 页签一：我的课程 ============================ */

    private JComponent buildMyCoursesPanel() throws SQLException {
        myCourseTable = SwingUtil.readOnlyTable(new String[]{"课程编号", "课程名称", "学分", "学期"});
        fillCourses(myCourseTable, service.myCourses(teacherId));
        myCourseTable.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) openEntry();
            }
        });

        JToolBar bar = SwingUtil.toolbar();
        bar.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        bar.add(SwingUtil.button("录入 / 修改成绩", e -> openEntry()));
        bar.add(SwingUtil.button("成绩统计", e -> {
            Course c = selectedCourse(myCourseTable);
            if (c != null) showAnalysis(c);
        }));
        bar.addSeparator();
        bar.add(SwingUtil.button("导入 Excel", e -> importExcel()));
        bar.add(SwingUtil.button("导出 Excel", e -> exportExcel()));
        bar.add(SwingUtil.button("下载导入模板", e -> downloadTemplate()));

        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setBorder(BorderFactory.createEmptyBorder(6, 10, 8, 10));
        p.add(bar, BorderLayout.NORTH);
        p.add(new JScrollPane(myCourseTable), BorderLayout.CENTER);
        p.add(hintLabel("提示：双击课程行可直接进入成绩录入界面。"), BorderLayout.SOUTH);
        return p;
    }

    /** 把课程列表填入表格（前四列：编号、名称、学分、学期） */
    private void fillCourses(JTable table, List<Course> courses) {
        Object[][] rows = new Object[courses.size()][];
        for (int i = 0; i < courses.size(); i++) {
            Course c = courses.get(i);
            rows[i] = new Object[]{c.getCourseNo(), c.getName(),
                    c.getCredit() == null ? "" : c.getCredit().toPlainString(), c.getTerm()};
        }
        SwingUtil.fillTable(table, rows);
    }

    /** 取表格中选中的课程，未选中时给出提示并返回 null */
    private Course selectedCourse(JTable table) {
        int row = table.getSelectedRow();
        if (row < 0) {
            SwingUtil.info(this, "请先在表格中选择一门课程");
            return null;
        }
        return courseIndex.get(String.valueOf(table.getModel().getValueAt(row, 0)));
    }

    private void openEntry() {
        Course c = selectedCourse(myCourseTable);
        if (c == null) return;
        if (!Integer.valueOf(teacherId).equals(c.getTeacherId())) {
            SwingUtil.info(this, "只能录入本人讲授课程的成绩");
            return;
        }
        new ScoreEntryDialog(this, user, c).setVisible(true);
    }

    /* ---------- 我的课程：Excel 导入 / 导出 / 模板 ---------- */

    private void importExcel() {
        Course c = selectedCourse(myCourseTable);
        if (c == null) return;
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
                "Excel 文件（xlsx / xls）", "xlsx", "xls"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = chooser.getSelectedFile();
        if (!SwingUtil.confirm(this, "将把 \"" + file.getName() + "\" 中的成绩导入课程“"
                + c.getName() + "”，已有成绩会被覆盖。是否继续？")) {
            return;
        }
        try {
            SwingUtil.showText(this, "导入结果",
                    service.importExcel(file, c.getId(), c.getTerm(), user.getUsername()).report());
        } catch (Exception e) {
            SwingUtil.error(this, "导入失败，请确认文件为 Excel 且格式与模板一致：\n" + e.getMessage());
        }
    }

    private void exportExcel() {
        Course c = selectedCourse(myCourseTable);
        if (c == null) return;
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(c.getName() + "_成绩单.xlsx"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            List<Score> scores = service.courseScores(c.getId(), c.getTerm());
            service.exportExcel(scores, chooser.getSelectedFile(), user.getUsername());
            SwingUtil.info(this, "已导出 " + scores.size() + " 条成绩到\n"
                    + chooser.getSelectedFile().getAbsolutePath());
        } catch (Exception e) {
            SwingUtil.error(this, "导出失败：" + e.getMessage());
        }
    }

    private void downloadTemplate() {
        Course c = selectedCourse(myCourseTable);
        if (c == null) return;
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("导入模板_" + c.getName() + ".xlsx"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            service.exportTemplate(chooser.getSelectedFile(), c.getName(), c.getTerm());
            SwingUtil.info(this, "导入模板已保存，请按模板填写后导入");
        } catch (Exception e) {
            SwingUtil.error(this, "保存模板失败：" + e.getMessage());
        }
    }

    /* ============================ 页签二：所有课程 ============================ */

    private JComponent buildAllCoursesPanel() throws SQLException {
        List<Course> all = service.allCourses();
        JTable table = SwingUtil.readOnlyTable(
                new String[]{"课程编号", "课程名称", "学分", "学期", "任课教师", "备注"});
        Object[][] rows = new Object[all.size()][];
        for (int i = 0; i < all.size(); i++) {
            Course c = all.get(i);
            boolean own = Integer.valueOf(teacherId).equals(c.getTeacherId());
            rows[i] = new Object[]{c.getCourseNo(), c.getName(),
                    c.getCredit() == null ? "" : c.getCredit().toPlainString(), c.getTerm(),
                    c.getTeacherName() == null ? "未安排" : c.getTeacherName(),
                    own ? "我的课程" : ""};
        }
        SwingUtil.fillTable(table, rows);
        table.setDefaultRenderer(Object.class, new OwnCourseRenderer());

        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setBorder(BorderFactory.createEmptyBorder(6, 10, 8, 10));
        p.add(new JScrollPane(table), BorderLayout.CENTER);
        p.add(hintLabel("提示：蓝色高亮的行为本人讲授的课程，共 "
                + service.myCourses(teacherId).size() + " 门。"), BorderLayout.SOUTH);
        return p;
    }

    /** 本人课程行：浅蓝底 + 蓝色加粗字体 */
    private class OwnCourseRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                      boolean foc, int row, int col) {
            Component comp = super.getTableCellRendererComponent(t, v, sel, foc, row, col);
            setHorizontalAlignment(CENTER);
            Course c = courseIndex.get(String.valueOf(t.getModel().getValueAt(row, 0)));
            boolean own = c != null && Integer.valueOf(teacherId).equals(c.getTeacherId());
            comp.setForeground(sel ? t.getSelectionForeground() : own ? OWN_FG : t.getForeground());
            comp.setBackground(sel ? t.getSelectionBackground() : own ? OWN_BG : t.getBackground());
            comp.setFont(comp.getFont().deriveFont(own ? Font.BOLD : Font.PLAIN));
            return comp;
        }
    }

    /* ============================ 页签三：成绩查询 ============================ */

    private JComponent buildQueryPanel() throws SQLException {
        JPanel filter = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        queryTermBox.setFont(SwingUtil.FONT);
        queryClassBox.setFont(SwingUtil.FONT);
        filter.add(label("学期："));
        queryTermBox.addItem("全部学期");
        for (String t : service.allTerms()) queryTermBox.addItem(t);
        filter.add(queryTermBox);

        filter.add(label("课程："));
        queryCourseBox.addItem(null);
        for (Course c : service.allCourses()) queryCourseBox.addItem(c);
        setCourseRenderer(queryCourseBox);
        filter.add(queryCourseBox);

        filter.add(label("班级："));
        queryClassBox.addItem("全部班级");
        for (String c : service.allClasses()) queryClassBox.addItem(c);
        filter.add(queryClassBox);

        JButton queryBtn = SwingUtil.button("查 询", e -> runQuery());
        JButton exportBtn = SwingUtil.button("导出 Excel", e -> exportQuery());
        filter.add(queryBtn);
        filter.add(exportBtn);

        queryTable = SwingUtil.readOnlyTable(new String[]{"学号", "姓名", "班级", "学期",
                "课程编号", "课程名称", "成绩", "任课教师"});
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setBorder(BorderFactory.createEmptyBorder(6, 10, 8, 10));
        p.add(filter, BorderLayout.NORTH);
        p.add(new JScrollPane(queryTable), BorderLayout.CENTER);
        runQuery();
        return p;
    }

    /** 课程下拉框：显示"课程名（编号）" */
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

    /** 按学期 / 课程 / 班级三个条件查询成绩 */
    private void runQuery() {
        String term = queryTermBox.getSelectedIndex() <= 0 ? null : (String) queryTermBox.getSelectedItem();
        Course c = (Course) queryCourseBox.getSelectedItem();
        String className = queryClassBox.getSelectedIndex() <= 0 ? null : (String) queryClassBox.getSelectedItem();
        try {
            lastQuery = service.queryScores(term, c == null ? null : c.getId(), className);
            Object[][] rows = new Object[lastQuery.size()][];
            for (int i = 0; i < lastQuery.size(); i++) {
                Score sc = lastQuery.get(i);
                rows[i] = new Object[]{sc.getStudentNo(), sc.getStudentName(), sc.getClassName(),
                        sc.getTerm(), sc.getCourseNo(), sc.getCourseName(),
                        sc.getTotal() == null ? "未录入" : sc.getTotal().toPlainString(),
                        sc.getTeacherName() == null ? "-" : sc.getTeacherName()};
            }
            SwingUtil.fillTable(queryTable, rows);
        } catch (SQLException e) {
            SwingUtil.error(this, "查询失败：" + e.getMessage());
        }
    }

    private void exportQuery() {
        if (lastQuery.isEmpty()) {
            SwingUtil.info(this, "当前查询结果为空，无需导出");
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("成绩查询结果.xlsx"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            service.exportExcel(lastQuery, chooser.getSelectedFile(), user.getUsername());
            SwingUtil.info(this, "已导出 " + lastQuery.size() + " 条成绩到\n"
                    + chooser.getSelectedFile().getAbsolutePath());
        } catch (Exception e) {
            SwingUtil.error(this, "导出失败：" + e.getMessage());
        }
    }

    /* ============================ 页签四：成绩分析 ============================ */

    private JComponent buildAnalysisPanel() throws SQLException {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        /* 筛选：课程 + 班级 */
        JPanel filter = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filter.add(label("课程："));
        for (Course c : service.allCourses()) anaCourseBox.addItem(c);
        setCourseRenderer(anaCourseBox);
        List<Course> mine = service.myCourses(teacherId);
        if (!mine.isEmpty()) anaCourseBox.setSelectedItem(mine.get(0));   // 默认分析自己的第一门课
        filter.add(anaCourseBox);
        filter.add(label("班级："));
        anaClassBox.addItem("全部班级");
        for (String c : service.allClasses()) anaClassBox.addItem(c);
        anaClassBox.setFont(SwingUtil.FONT);
        filter.add(anaClassBox);
        filter.add(SwingUtil.button("统 计", e -> refreshAnalysis()));
        panel.add(filter, BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(0, 8));
        body.add(buildKpiPanel(), BorderLayout.NORTH);

        chartHost = new JPanel(new GridLayout(1, 2, 10, 10));
        body.add(chartHost, BorderLayout.CENTER);
        anaInfo = new JLabel(" ", SwingConstants.CENTER);
        anaInfo.setFont(SwingUtil.FONT);
        anaInfo.setForeground(com.ssms.ui.theme.Theme.MUTED);
        body.add(anaInfo, BorderLayout.SOUTH);
        panel.add(body, BorderLayout.CENTER);

        refreshAnalysis();
        return panel;
    }

    /** 五个统计指标卡片 */
    private JComponent buildKpiPanel() {
        JPanel p = new JPanel(new GridLayout(1, KPI_NAMES.length, 12, 0));
        Theme.IconKind[] kinds = {Theme.IconKind.USERS, Theme.IconKind.CHART,
                Theme.IconKind.DOC, Theme.IconKind.DOC, Theme.IconKind.SHIELD};
        Color[] colors = {Theme.CYAN, Theme.ACCENT_HL, Theme.PURPLE, Theme.ORANGE, Theme.GREEN};
        for (int i = 0; i < KPI_NAMES.length; i++) {
            kpiCards[i] = Theme.statCard(KPI_NAMES[i], kinds[i], colors[i]);
            p.add(kpiCards[i]);
        }
        return p;
    }

    /** 刷新指标、分数段分布图与班级对比图 */
    private void refreshAnalysis() {
        Course c = (Course) anaCourseBox.getSelectedItem();
        if (c == null) {
            SwingUtil.info(this, "请先选择要统计的课程");
            return;
        }
        String className = anaClassBox.getSelectedIndex() <= 0 ? null : (String) anaClassBox.getSelectedItem();
        try {
            double[] st = service.stats(c.getId(), c.getTerm(), className);
            if (st == null) {
                for (com.ssms.ui.theme.StatCard card : kpiCards) card.setValue("-");
            } else {
                kpiCards[0].setValue(String.valueOf((int) st[0]));
                kpiCards[1].setValue(String.format("%.1f", st[1]));
                kpiCards[2].setValue(String.format("%.1f", st[2]));
                kpiCards[3].setValue(String.format("%.1f", st[3]));
                kpiCards[4].setValue(String.format("%.1f%%", st[4] * 100.0 / st[0]));
            }
            int[] dist = GPACalUtil.distribution(service.rawScores(c.getId(), c.getTerm(), className));
            Map<String, Double> cmp = service.compareClasses(c.getId(), c.getTerm());

            chartHost.removeAll();
            chartHost.add(ChartUtil.wrap(ChartUtil.distributionBarChart(dist, "分数段分布")));
            chartHost.add(ChartUtil.wrap(ChartUtil.comparisonBarChart(cmp, "各班级平均分对比", "班级")));
            chartHost.revalidate();
            chartHost.repaint();

            anaInfo.setText("课程：" + c.getName() + "（" + c.getCourseNo() + "）　学期：" + c.getTerm()
                    + "　任课教师：" + (c.getTeacherName() == null ? "-" : c.getTeacherName())
                    + "　统计范围：" + (className == null ? "全部班级" : className));
        } catch (SQLException e) {
            SwingUtil.error(this, "统计失败：" + e.getMessage());
        }
    }

    /** 从"我的课程"跳转到成绩分析页 */
    private void showAnalysis(Course c) {
        anaCourseBox.setSelectedItem(c);
        selectPage(3);
        refreshAnalysis();
    }

    private JLabel label(String text) {
        JLabel lb = new JLabel(text);
        lb.setFont(SwingUtil.FONT);
        return lb;
    }

    private JLabel hintLabel(String text) {
        JLabel lb = new JLabel(text);
        lb.setFont(SwingUtil.FONT);
        lb.setForeground(com.ssms.ui.theme.Theme.MUTED);
        lb.setBorder(BorderFactory.createEmptyBorder(2, 4, 0, 4));
        return lb;
    }
}
