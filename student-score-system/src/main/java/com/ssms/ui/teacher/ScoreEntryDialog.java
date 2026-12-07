package com.ssms.ui.teacher;

import com.ssms.model.Course;
import com.ssms.model.Score;
import com.ssms.model.Sc;
import com.ssms.model.Student;
import com.ssms.model.User;
import com.ssms.service.ImportResult;
import com.ssms.service.TeacherService;
import com.ssms.util.ScoreRule;
import com.ssms.util.SwingUtil;

import javax.swing.*;
import javax.swing.event.TableModelEvent;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 成绩录入窗口 v2.0（教师端）。
 *
 * <p>录入名单来自选课表（sc）——只有选了课的学生才会出现在名单里；
 * 平时 / 期末两列直接编辑，总评按课程权重自动计算（灰色只读）；
 * 保存前逐行校验，全部合法才事务写库并写入审计表；
 * 另提供补考记录页签、添加选课学生、Excel 导入导出。</p>
 */
public class ScoreEntryDialog extends JDialog {

    private static final String[] COLUMNS = {"学号", "姓名", "班级",
            "平时（0-100）", "期末（0-100）", "总评（自动）", "状态"};
    private static final int COL_REGULAR = 3;
    private static final int COL_FINAL   = 4;
    private static final int COL_TOTAL   = 5;
    private static final Color DIRTY_BG = new Color(0x3B2E13);   // 待保存行底色
    private static final Color FAIL_FG = com.ssms.ui.theme.Theme.RED;

    private final User user;
    private final Course course;
    private final TeacherService service = new TeacherService();

    private JComboBox<String> classBox = new JComboBox<>();
    private JTabbedPane tabs = new JTabbedPane();
    private DefaultTableModel model;
    private JTable table;
    private DefaultTableModel makeupModel;
    private JLabel statusLabel;

    /** 打开界面时数据库中的期末成绩行：学号 -> Score */
    private Map<String, Score> loaded = new HashMap<>();
    /** 已修改但尚未保存的行号 */
    private java.util.Set<Integer> dirty = new java.util.HashSet<>();

    public ScoreEntryDialog(Frame owner, User user, Course course) {
        super(owner, "成绩录入 - " + course.getName() + "（" + course.getTerm() + "）");
        this.user = user;
        this.course = course;
        setSize(1020, 680);
        setMinimumSize(new Dimension(900, 540));
        SwingUtil.center(this);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        /* 班级筛选（仅影响“添加选课学生”对话框的默认班级） */
        try {
            for (String c : service.allClasses()) classBox.addItem(c);
        } catch (SQLException e) {
            SwingUtil.error(this, "加载班级失败：" + e.getMessage());
        }
        classBox.insertItemAt("全部班级", 0);
        classBox.setSelectedIndex(0);
        classBox.setFont(SwingUtil.FONT);

        add(buildToolbar(), BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
        tabs.addTab("期末成绩录入", buildEntryPanel());
        tabs.addTab("补考 / 重修记录", buildMakeupPanel());

        statusLabel = new JLabel(" ", SwingConstants.LEFT);
        statusLabel.setFont(SwingUtil.FONT);
        statusLabel.setBorder(BorderFactory.createEmptyBorder(6, 12, 8, 12));
        add(statusLabel, BorderLayout.SOUTH);

        reload();
    }

    /* ============================ 界面构建 ============================ */

    private JToolBar buildToolbar() {
        JToolBar bar = SwingUtil.toolbar();
        bar.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        bar.add(new JLabel("班级（添加选课时默认）："));
        bar.add(classBox);
        bar.addSeparator();
        bar.add(SwingUtil.button("刷新", e -> reload()));
        bar.add(SwingUtil.button("保存全部", e -> saveAll()));
        bar.add(SwingUtil.button("删除选中成绩", e -> deleteSelected()));
        bar.addSeparator();
        bar.add(SwingUtil.button("添加选课学生", e -> addStudents()));
        bar.addSeparator();
        bar.add(SwingUtil.button("下载导入模板", e -> downloadTemplate()));
        bar.add(SwingUtil.button("导入 Excel", e -> importExcel()));
        bar.add(SwingUtil.button("导出 Excel", e -> exportExcel()));
        return bar;
    }

    private JComponent buildEntryPanel() {
        model = new DefaultTableModel(COLUMNS, 0) {
            @Override public boolean isCellEditable(int r, int c) {
                return c == COL_REGULAR || c == COL_FINAL;
            }
        };
        table = new JTable(model);
        table.setRowHeight(30);
        table.setFont(SwingUtil.FONT);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setFont(SwingUtil.FONT.deriveFont(Font.BOLD));
        table.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        table.setDefaultRenderer(Object.class, new EntryRenderer());

        model.addTableModelListener(e -> {
            if (e.getType() == TableModelEvent.UPDATE
                    && (e.getColumn() == COL_REGULAR || e.getColumn() == COL_FINAL)) {
                markDirty(e.getFirstRow());
            }
        });
        /* 按内容自适应列宽：表头“平时（0-100）”等长标题不再被截断 */
        SwingUtil.fitColumns(table, new int[]{140, 120, 130, 140, 140, 120, 100});
        return new JScrollPane(table);
    }

    private JComponent buildMakeupPanel() {
        makeupModel = new DefaultTableModel(
                new String[]{"学号", "姓名", "班级", "考试类型", "平时", "期末", "总评"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable t = new JTable(makeupModel);
        t.setRowHeight(30);
        t.setFont(SwingUtil.FONT);
        t.setFillsViewportHeight(true);
        t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0, 0));
        t.getTableHeader().setFont(SwingUtil.FONT.deriveFont(Font.BOLD));
        SwingUtil.fitColumns(t, new int[]{140, 120, 130, 110, 100, 100, 100});
        return new JScrollPane(t);
    }

    /* ============================ 数据加载 ============================ */

    private String selectedClass() {
        return classBox.getSelectedIndex() <= 0 ? null : (String) classBox.getSelectedItem();
    }

    /** 重新读取选课名单与成绩，填充两个页签 */
    private void reload() {
        try {
            List<Sc> selections = service.entryList(course.getId(), course.getTerm());
            /* 一次取出本课程本学期的全部期末成绩，按学生 id 建索引后内存匹配
               （旧实现每处理一个学生都重查一遍全班成绩，名单越大查询次数越多） */
            Map<Integer, Score> byStudent = new HashMap<>();
            for (Score s : service.courseScores(course.getId(), course.getTerm())) {
                byStudent.put(s.getStudentId(), s);
            }
            model.setRowCount(0);
            makeupModel.setRowCount(0);
            loaded.clear();
            dirty.clear();

            int entered = 0;
            for (Sc sc : selections) {
                Score full = byStudent.get(sc.getStudentId());
                loaded.put(sc.getStudentNo(), full);
                if (full != null) entered++;

                model.addRow(new Object[]{
                        sc.getStudentNo(), sc.getStudentName(), sc.getClassName(),
                        full == null || full.getRegular() == null ? "" : full.getRegular().toPlainString(),
                        full == null || full.getFinalScore() == null ? "" : full.getFinalScore().toPlainString(),
                        full == null || full.getTotal() == null ? "未录入" : full.getTotal().toPlainString(),
                        full == null ? "未录入" : "已录入"});
            }
            /* 补考 / 重修记录 */
            for (Score sc : service.makeupScores(course.getId(), course.getTerm())) {
                makeupModel.addRow(new Object[]{sc.getStudentNo(), sc.getStudentName(),
                        sc.getClassName(), sc.getExamType(),
                        sc.getRegular() == null ? "-" : sc.getRegular().toPlainString(),
                        sc.getFinalScore() == null ? "-" : sc.getFinalScore().toPlainString(),
                        sc.getTotal() == null ? "-" : sc.getTotal().toPlainString()});
            }
            SwingUtil.fitColumns(table, new int[]{140, 120, 130, 140, 140, 120, 100});
            statusLabel.setText(String.format(
                    "选课名单 %d 人，已录入 %d 条期末成绩。　课程：%s　学期：%s　"
                    + "（总评 = 平时×%.0f%% + 期末×%.0f%%，自动计算）",
                    selections.size(), entered, course.getName(), course.getTerm(),
                    course.getRegularRatio() == null ? 30
                            : course.getRegularRatio().doubleValue() * 100,
                    100 - (course.getRegularRatio() == null ? 30
                            : course.getRegularRatio().doubleValue() * 100)));
        } catch (SQLException e) {
            SwingUtil.error(this, "加载成绩失败：" + e.getMessage());
        }
    }

    /** 编辑后标记行状态并自动计算总评 */
    private void markDirty(int row) {
        if (row < 0 || row >= model.getRowCount()) return;
        String no = String.valueOf(model.getValueAt(row, 0));
        String regText = String.valueOf(model.getValueAt(row, COL_REGULAR)).trim();
        String finText = String.valueOf(model.getValueAt(row, COL_FINAL)).trim();

        Score old = loaded.get(no);
        String status;
        BigDecimal total = null;
        try {
            if (ScoreRule.isBlank(regText) && ScoreRule.isBlank(finText)) {
                status = old == null ? "未录入" : "待保存";
            } else {
                BigDecimal reg = ScoreRule.parse(regText);
                BigDecimal fin = ScoreRule.parse(finText);
                total = TeacherService.calcTotal(reg, fin, course.getRegularRatio());
                boolean same = old != null && old.getRegular() != null
                        && old.getRegular().compareTo(reg) == 0
                        && old.getFinalScore() != null
                        && old.getFinalScore().compareTo(fin) == 0;
                status = same ? "已录入" : "待保存";
            }
        } catch (IllegalArgumentException e) {
            status = "待保存";
        }
        dirty.remove(row);
        if ("待保存".equals(status)) dirty.add(row);
        model.setValueAt(total == null ? "未录入" : total.toPlainString(), row, COL_TOTAL);
        model.setValueAt(status, row, 6);
    }

    /* ============================ 保存 / 删除 ============================ */

    /** 保存全部：逐行校验，全部合法才写库（含审计留痕） */
    private void saveAll() {
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
        LinkedHashMap<String, String[]> entries = new LinkedHashMap<>();
        List<String> errors = new ArrayList<>();
        for (int r = 0; r < model.getRowCount(); r++) {
            String no = String.valueOf(model.getValueAt(r, 0));
            String name = String.valueOf(model.getValueAt(r, 1));
            String reg = String.valueOf(model.getValueAt(r, COL_REGULAR)).trim();
            String fin = String.valueOf(model.getValueAt(r, COL_FINAL)).trim();
            if (reg.isEmpty() && fin.isEmpty()) continue;
            try {
                ScoreRule.parse(reg);
                ScoreRule.parse(fin);
                entries.put(no, new String[]{reg, fin});
            } catch (IllegalArgumentException e) {
                errors.add("第 " + (r + 1) + " 行（" + no + " " + name + "）：" + e.getMessage());
            }
        }
        if (!errors.isEmpty()) {
            SwingUtil.showText(this, "有 " + errors.size() + " 行成绩不合法，本次未保存任何数据",
                    String.join("\n", errors));
            return;
        }
        if (entries.isEmpty()) {
            SwingUtil.info(this, "没有填写任何成绩，无需保存");
            return;
        }
        try {
            List<String> dbErrors = service.saveScores(
                    course.getId(), course.getTerm(), entries, user.getUsername());
            if (!dbErrors.isEmpty()) {
                SwingUtil.showText(this, "保存失败", String.join("\n", dbErrors));
                return;
            }
            SwingUtil.info(this, "保存成功，共写入 " + entries.size()
                    + " 条成绩（变更已留痕，可在管理员端审计页查看）");
            reload();
        } catch (SQLException e) {
            SwingUtil.showException(this, "保存成绩", e);
        }
    }

    /** 删除选中学生的本课程成绩（留痕） */
    private void deleteSelected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            SwingUtil.info(this, "请先选中要删除成绩的学生");
            return;
        }
        String no = String.valueOf(model.getValueAt(row, 0));
        String name = String.valueOf(model.getValueAt(row, 1));
        Score old = loaded.get(no);
        if (old == null) {
            SwingUtil.info(this, "学生 " + no + " " + name + " 尚未录入成绩，无需删除");
            return;
        }
        if (!SwingUtil.confirm(this, "确定删除 " + no + " " + name + " 的“"
                + course.getName() + "”成绩吗？（删除会留痕）")) {
            return;
        }
        try {
            service.deleteScore(old.getId(), user.getUsername());
            reload();
        } catch (SQLException e) {
            SwingUtil.showException(this, "删除成绩", e);
        }
    }

    /* ============================ 添加选课学生 ============================ */

    /** 打开“添加选课学生”对话框：列出未选该课程的学生，勾选后批量加入 */
    private void addStudents() {
        try {
            List<Student> candidates = service.students(selectedClass());
            List<Student> pickable = new ArrayList<>();
            for (Student s : candidates) {
                boolean selected = false;
                for (Sc sc : service.entryList(course.getId(), course.getTerm())) {
                    if (sc.getStudentId() == s.getId()) { selected = true; break; }
                }
                if (!selected && "在读".equals(s.getStatus())) pickable.add(s);
            }
            if (pickable.isEmpty()) {
                SwingUtil.info(this, "该班级下没有可添加的学生（可能都已选课或非在读状态）");
                return;
            }
            DefaultTableModel m = new DefaultTableModel(
                    new String[]{"选", "学号", "姓名", "班级"}, 0) {
                @Override public boolean isCellEditable(int r, int c) { return c == 0; }
                @Override public Class<?> getColumnClass(int c) {
                    return c == 0 ? Boolean.class : Object.class;
                }
            };
            for (Student s : pickable) {
                m.addRow(new Object[]{false, s.getStudentNo(), s.getName(), s.getClassName()});
            }
            JTable t = new JTable(m);
            t.setRowHeight(28);
            t.setFont(SwingUtil.FONT);
            JScrollPane sp = new JScrollPane(t);
            sp.setPreferredSize(new Dimension(420, 320));
            int ok = JOptionPane.showConfirmDialog(this, sp,
                    "添加选课学生（班级：" + selectedClass() + "，共 "
                            + pickable.size() + " 人可选）",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (ok != JOptionPane.OK_OPTION) return;
            List<Integer> ids = new ArrayList<>();
            for (int r = 0; r < t.getRowCount(); r++) {
                if (Boolean.TRUE.equals(t.getValueAt(r, 0))) {
                    ids.add(pickable.get(r).getId());
                }
            }
            if (ids.isEmpty()) {
                SwingUtil.info(this, "请先勾选要添加的学生");
                return;
            }
            int added = service.addStudentsToCourse(ids, course.getId(), course.getTerm());
            com.ssms.util.LogUtil.log(user.getUsername(), "添加选课",
                    "课程 " + course.getName() + " 新增选课 " + added + " 人");
            SwingUtil.info(this, "已添加 " + added + " 名学生选课");
            reload();
        } catch (SQLException e) {
            SwingUtil.error(this, "添加选课失败：" + e.getMessage());
        }
    }

    /* ============================ Excel 导入导出 ============================ */

    private List<com.ssms.model.Score> currentScores() throws SQLException {
        return service.courseScores(course.getId(), course.getTerm());
    }

    private void downloadTemplate() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("导入模板_" + course.getName() + ".xlsx"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            service.exportTemplate(chooser.getSelectedFile(), course.getName(), course.getTerm());
            SwingUtil.info(this, "导入模板已保存（学号 / 平时 / 期末 三列），请填写后导入");
        } catch (Exception e) {
            SwingUtil.error(this, "保存模板失败：" + e.getMessage());
        }
    }

    private void exportExcel() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(course.getName() + "_成绩单.xlsx"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            List<com.ssms.model.Score> scores = currentScores();
            service.exportExcel(scores, chooser.getSelectedFile(), user.getUsername());
            SwingUtil.info(this, "已导出 " + scores.size() + " 条成绩到\n"
                    + chooser.getSelectedFile().getAbsolutePath());
        } catch (Exception e) {
            SwingUtil.error(this, "导出失败：" + e.getMessage());
        }
    }

    private void importExcel() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
                "Excel 文件（xlsx / xls）", "xlsx", "xls"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = chooser.getSelectedFile();
        if (!SwingUtil.confirm(this, "将把 \"" + file.getName() + "\" 中的成绩导入课程“"
                + course.getName() + "”（期末类型），已有成绩会被覆盖。是否继续？")) {
            return;
        }
        try {
            ImportResult result = service.importExcel(file, course.getId(), course.getTerm(),
                    user.getUsername());
            SwingUtil.showText(this, "导入结果", result.report());
            reload();
        } catch (Exception e) {
            SwingUtil.error(this, "导入失败，请确认文件为 Excel 且格式与模板一致：\n" + e.getMessage());
        }
    }

    /* ============================ 渲染器 ============================ */

    /** 待保存行浅黄底、总评不及格红色加粗、总评列只读灰底 */
    private class EntryRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                      boolean foc, int row, int col) {
            Component comp = super.getTableCellRendererComponent(t, v, sel, foc, row, col);
            setHorizontalAlignment(CENTER);
            boolean failed = col == COL_TOTAL && v != null && !"未录入".equals(v.toString());
            if (failed) {
                try {
                    failed = Double.parseDouble(v.toString()) < 60;
                } catch (NumberFormatException e) {
                    failed = false;
                }
            }
            comp.setForeground(sel ? t.getSelectionForeground()
                    : failed ? FAIL_FG : t.getForeground());
            comp.setFont(comp.getFont().deriveFont(failed ? Font.BOLD : Font.PLAIN));
            if (col == COL_TOTAL) {
                comp.setBackground(sel ? t.getSelectionBackground() : new Color(0x11161D));
            } else {
                comp.setBackground(sel ? t.getSelectionBackground()
                        : dirty.contains(row) ? DIRTY_BG : t.getBackground());
            }
            return comp;
        }
    }
}
