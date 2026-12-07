package com.ssms.ui.admin;

import com.ssms.model.ClassInfo;
import com.ssms.model.Course;
import com.ssms.model.ScoreLog;
import com.ssms.model.Student;
import com.ssms.model.Teacher;
import com.ssms.model.User;
import com.ssms.service.AdminService;
import com.ssms.ui.admin.EntityFormDialog.Field;
import com.ssms.ui.BaseMainFrame;
import com.ssms.ui.theme.Theme;
import com.ssms.util.ChartUtil;
import com.ssms.util.SwingUtil;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.io.File;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

/**
 * 管理员端主界面 v2.0（九个页签）：
 * 学生 / 教师 / 课程 / 班级 / 账号管理、操作日志、学业预警名单、
 * 成绩变更审计、数据总览（含全库备份）。
 */
public class AdminMainFrame extends BaseMainFrame {

    private static final Color MAIN = Theme.ACCENT_HL;
    private static final Color GRID = Theme.BORDER;
    private static final Color OK_FG = Theme.GREEN;
    private static final Color STOP_FG = Theme.RED;
    private static final String[] GENDERS = {"男", "女"};
    private static final String[] STATUS = {"在读", "休学", "退学"};

    private final AdminService service = new AdminService();

    private JComboBox<String> stuClassBox = new JComboBox<>();
    private JComboBox<String> stuStatusBox = new JComboBox<>();
    private JTextField stuKeyword = new JTextField(12);
    private JTextField teacherKeyword = new JTextField(12);
    private JTable stuTable, teacherTable, courseTable, classTable, accountTable, warnTable, auditTable;
    private JTextArea logArea;
    private JPanel overviewBody;
    private Map<String, Teacher> teacherByNo = new LinkedHashMap<>();
    private Map<String, ClassInfo> classById = new LinkedHashMap<>();

    public AdminMainFrame(User user) {
        super(user, "管理员端", 1220, 790);
        addTab("学生管理", "学生档案增删改查（班级 / 学籍状态），新增自动开通账号",
                Theme.IconKind.USERS, this::buildStudentPanel);
        addTab("教师管理", "教师档案增删改查，仍在担任课程的教师不可删除",
                Theme.IconKind.USER, this::buildTeacherPanel);
        addTab("课程管理", "课程性质 / 学时 / 平时成绩权重 / 任课教师维护",
                Theme.IconKind.BOOK, this::buildCoursePanel);
        addTab("班级管理", "班级实体增删改（年级 / 专业 / 班主任）与统计",
                Theme.IconKind.TABLE, this::buildClassPanel);
        addTab("账号管理", "重置密码、启用停用、删除登录账号",
                Theme.IconKind.SHIELD, this::buildAccountPanel);
        addTab("操作日志", "登录、成绩录入、数据变更等关键操作记录",
                Theme.IconKind.LIST, this::buildLogPanel);
        addTab("学业预警", "挂科学生名单（补考通过自动消除），可导出 Excel",
                Theme.IconKind.QUERY, this::buildWarningPanel);
        addTab("成绩审计", "成绩变更留痕查询：谁在什么时候把成绩从多少改成了多少",
                Theme.IconKind.DOC, this::buildAuditPanel);
        addTab("数据总览", "统计卡片、图表与全库备份",
                Theme.IconKind.DB, this::buildOverviewPanel);
        selectPage(0);
    }

    /** 注册一个标签页；某个页面加载失败不影响其他页面 */
    private void addTab(String title, String subtitle, Theme.IconKind icon,
                        Callable<JComponent> builder) {
        try {
            addPage(title, subtitle, icon, builder.call());
        } catch (Exception e) {
            addPage(title, subtitle, icon,
                    new JLabel("页面加载失败：" + e.getMessage(), SwingConstants.CENTER));
            SwingUtil.error(this, "加载“" + title + "”失败：" + e.getMessage());
        }
    }

    /* ============================ 学生管理 ============================ */

    private JComponent buildStudentPanel() throws SQLException {
        stuTable = SwingUtil.readOnlyTable(new String[]{"学号", "姓名", "性别", "班级", "学籍状态", "联系电话"});
        stuClassBox.setFont(SwingUtil.FONT);
        stuStatusBox.setFont(SwingUtil.FONT);
        stuKeyword.setFont(SwingUtil.FONT);
        refreshClassFilter();
        stuStatusBox.addItem("全部状态");
        for (String st : STATUS) stuStatusBox.addItem(st);
        stuClassBox.addActionListener(e -> loadStudents());
        stuStatusBox.addActionListener(e -> loadStudents());
        stuKeyword.addActionListener(e -> loadStudents());

        JPanel filter = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filter.add(label("班级："));
        filter.add(stuClassBox);
        filter.add(label("学籍状态："));
        filter.add(stuStatusBox);
        filter.add(label("关键字："));
        filter.add(stuKeyword);
        filter.add(SwingUtil.button("查 询", e -> loadStudents()));

        JToolBar bar = toolbar();
        bar.add(SwingUtil.button("新增学生", e -> addStudent()));
        bar.add(SwingUtil.button("修改学生", e -> editStudent()));
        bar.add(SwingUtil.button("删除学生", e -> deleteStudent()));

        loadStudents();
        return withToolbar(filter, bar, new JScrollPane(stuTable),
                "提示：新增学生自动开通账号（登录名为学号，初始密码 "
                        + AdminService.INIT_PASSWORD + "）；删除学生事务级联清理成绩 / 选课 / 账号。");
    }

    private void refreshClassFilter() throws SQLException {
        Object sel = stuClassBox.getItemCount() > 0 && stuClassBox.getSelectedIndex() > 0
                ? stuClassBox.getSelectedItem() : null;
        stuClassBox.removeAllItems();
        stuClassBox.addItem("全部班级");
        for (ClassInfo c : service.classes()) stuClassBox.addItem(c.getName());
        stuClassBox.setSelectedItem(sel == null ? "全部班级" : sel);
    }

    private void loadStudents() {
        try {
            String clsName = stuClassBox.getSelectedIndex() <= 0
                    ? null : (String) stuClassBox.getSelectedItem();
            Integer classId = null;
            for (ClassInfo c : service.classes()) {
                if (c.getName().equals(clsName)) classId = c.getId();
            }
            String status = stuStatusBox.getSelectedIndex() <= 0
                    ? null : (String) stuStatusBox.getSelectedItem();
            String kw = stuKeyword.getText().trim();
            List<Student> list = service.students(classId, status, kw.isEmpty() ? null : kw);
            Object[][] rows = new Object[list.size()][];
            for (int i = 0; i < list.size(); i++) {
                Student s = list.get(i);
                rows[i] = new Object[]{s.getStudentNo(), s.getName(), s.getGender(),
                        s.getClassName(), s.getStatus(), s.getPhone()};
            }
            SwingUtil.fillTable(stuTable, rows);
            SwingUtil.fitColumns(stuTable, new int[]{130, 100, 70, 120, 90, 130});
        } catch (SQLException e) {
            SwingUtil.showException(this, "加载学生", e);
        }
    }

    /** 学生表单：新增或修改 */
    private Student studentForm(boolean isNew) throws SQLException {
        Student current = isNew ? null : selectedStudent();
        if (!isNew && current == null) return null;
        List<ClassInfo> classes = service.classes();
        EntityFormDialog d = new EntityFormDialog(this, isNew ? "新增学生" : "修改学生",
                Arrays.asList(
                        isNew ? Field.text("学号", "") : Field.readonly("学号", current.getStudentNo()),
                        Field.text("姓名", current == null ? "" : current.getName()),
                        Field.combo("性别", current == null ? "男" : current.getGender(), GENDERS, null),
                        Field.combo("班级", classByIdOf(current == null ? null : current.getClassId()),
                                classes.toArray(),
                                c -> c == null ? "" : ((ClassInfo) c).getName()
                                        + "（" + ((ClassInfo) c).getGrade() + "）"),
                        Field.combo("学籍状态", current == null ? "在读" : current.getStatus(),
                                STATUS, null),
                        Field.text("联系电话", current == null ? "" : current.getPhone())));
        d.setVisible(true);
        if (!d.isConfirmed()) return null;

        Object cls = d.value(3);
        Student s = new Student(d.text(0), d.text(1), d.text(2),
                cls instanceof ClassInfo ? ((ClassInfo) cls).getId() : null,
                d.text(4), d.text(5));
        String err = require(new String[][]{{"学号", s.getStudentNo()},
                {"姓名", s.getName()}});
        if (err != null) {
            SwingUtil.error(this, err);
            return null;
        }
        if (s.getClassId() == null) {
            SwingUtil.error(this, "请选择班级");
            return null;
        }
        return s;
    }

    private ClassInfo classByIdOf(Integer id) throws SQLException {
        if (id == null) return service.classes().isEmpty() ? null : service.classes().get(0);
        for (ClassInfo c : service.classes()) {
            if (c.getId().equals(id)) return c;
        }
        return null;
    }

    private Student selectedStudent() {
        int row = stuTable.getSelectedRow();
        if (row < 0) {
            SwingUtil.info(this, "请先在表格中选择一名学生");
            return null;
        }
        Student s = new Student();
        s.setStudentNo(cell(stuTable, row, 0));
        s.setName(cell(stuTable, row, 1));
        s.setGender(cell(stuTable, row, 2));
        String className = cell(stuTable, row, 3);
        try {
            for (ClassInfo c : service.classes()) {
                if (c.getName().equals(className)) s.setClassId(c.getId());
            }
        } catch (SQLException e) {
            SwingUtil.error(this, e.getMessage());
        }
        s.setStatus(cell(stuTable, row, 4));
        s.setPhone(cell(stuTable, row, 5));
        return s;
    }

    private void addStudent() {
        try {
            Student s = studentForm(true);
            if (s == null) return;
            String err = service.addStudent(s, user.getUsername());
            if (err != null) { SwingUtil.error(this, err); return; }
            SwingUtil.info(this, "新增成功，已开通账号 " + s.getStudentNo()
                    + "，初始密码 " + AdminService.INIT_PASSWORD);
            refreshClassFilter();
            loadStudents();
        } catch (SQLException e) {
            SwingUtil.error(this, "操作失败：" + e.getMessage());
        }
    }

    private void editStudent() {
        try {
            Student s = studentForm(false);
            if (s == null) return;
            service.updateStudent(s, user.getUsername());
            SwingUtil.info(this, "修改成功");
            refreshClassFilter();
            loadStudents();
        } catch (SQLException e) {
            SwingUtil.error(this, "操作失败：" + e.getMessage());
        }
    }

    private void deleteStudent() {
        try {
            Student s = selectedStudent();
            if (s == null) return;
            if (!SwingUtil.confirm(this, "确定删除学生 " + s.getStudentNo() + " " + s.getName()
                    + " 吗？\n其成绩、选课记录与登录账号会一并删除（事务级联），且无法恢复！")) {
                return;
            }
            String err = service.deleteStudent(s.getStudentNo(), user.getUsername());
            if (err != null) { SwingUtil.error(this, err); return; }
            SwingUtil.info(this, "删除成功");
            refreshClassFilter();
            loadStudents();
        } catch (SQLException e) {
            SwingUtil.error(this, "操作失败：" + e.getMessage());
        }
    }

    /* ============================ 教师管理 ============================ */

    private JComponent buildTeacherPanel() throws SQLException {
        teacherTable = SwingUtil.readOnlyTable(new String[]{"工号", "姓名", "性别", "职称", "联系电话"});
        teacherKeyword.setFont(SwingUtil.FONT);
        teacherKeyword.addActionListener(e -> loadTeachers());

        JPanel filter = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filter.add(label("关键字："));
        filter.add(teacherKeyword);
        filter.add(SwingUtil.button("查 询", e -> loadTeachers()));

        JToolBar bar = toolbar();
        bar.add(SwingUtil.button("新增教师", e -> addTeacher()));
        bar.add(SwingUtil.button("修改教师", e -> editTeacher()));
        bar.add(SwingUtil.button("删除教师", e -> deleteTeacher()));

        loadTeachers();
        return withToolbar(filter, bar, new JScrollPane(teacherTable),
                "提示：新增教师自动开通账号；仍在担任课程的教师不能删除。");
    }

    private void loadTeachers() {
        try {
            String kw = teacherKeyword.getText().trim();
            List<Teacher> list = service.teachers(kw.isEmpty() ? null : kw);
            Object[][] rows = new Object[list.size()][];
            for (int i = 0; i < list.size(); i++) {
                Teacher t = list.get(i);
                rows[i] = new Object[]{t.getTeacherNo(), t.getName(), t.getGender(),
                        t.getTitle(), t.getPhone()};
            }
            SwingUtil.fillTable(teacherTable, rows);
            SwingUtil.fitColumns(teacherTable, new int[]{120, 100, 70, 100, 130});
        } catch (SQLException e) {
            SwingUtil.showException(this, "加载教师", e);
        }
    }

    private Teacher teacherForm(boolean isNew) {
        Teacher current = isNew ? null : selectedTeacher();
        if (!isNew && current == null) return null;
        EntityFormDialog d = new EntityFormDialog(this, isNew ? "新增教师" : "修改教师",
                Arrays.asList(
                        isNew ? Field.text("工号", "") : Field.readonly("工号", current.getTeacherNo()),
                        Field.text("姓名", current == null ? "" : current.getName()),
                        Field.combo("性别", current == null ? "男" : current.getGender(), GENDERS, null),
                        Field.text("职称", current == null ? "" : current.getTitle()),
                        Field.text("联系电话", current == null ? "" : current.getPhone())));
        d.setVisible(true);
        if (!d.isConfirmed()) return null;
        Teacher t = new Teacher(d.text(0), d.text(1), d.text(2), d.text(3), d.text(4));
        String err = require(new String[][]{{"工号", t.getTeacherNo()}, {"姓名", t.getName()}});
        if (err != null) {
            SwingUtil.error(this, err);
            return null;
        }
        return t;
    }

    private Teacher selectedTeacher() {
        int row = teacherTable.getSelectedRow();
        if (row < 0) {
            SwingUtil.info(this, "请先在表格中选择一名教师");
            return null;
        }
        return new Teacher(cell(teacherTable, row, 0), cell(teacherTable, row, 1),
                cell(teacherTable, row, 2), cell(teacherTable, row, 3), cell(teacherTable, row, 4));
    }

    private void addTeacher() {
        try {
            Teacher t = teacherForm(true);
            if (t == null) return;
            String err = service.addTeacher(t, user.getUsername());
            if (err != null) { SwingUtil.error(this, err); return; }
            SwingUtil.info(this, "新增成功，已开通账号 " + t.getTeacherNo()
                    + "，初始密码 " + AdminService.INIT_PASSWORD);
            loadTeachers();
        } catch (SQLException e) {
            SwingUtil.error(this, "操作失败：" + e.getMessage());
        }
    }

    private void editTeacher() {
        try {
            Teacher t = teacherForm(false);
            if (t == null) return;
            service.updateTeacher(t, user.getUsername());
            SwingUtil.info(this, "修改成功");
            loadTeachers();
        } catch (SQLException e) {
            SwingUtil.error(this, "操作失败：" + e.getMessage());
        }
    }

    private void deleteTeacher() {
        try {
            Teacher t = selectedTeacher();
            if (t == null) return;
            if (!SwingUtil.confirm(this, "确定删除教师 " + t.getTeacherNo() + " "
                    + t.getName() + " 吗？其登录账号会一并删除。")) return;
            String err = service.deleteTeacher(t.getTeacherNo(), user.getUsername());
            if (err != null) { SwingUtil.error(this, err); return; }
            SwingUtil.info(this, "删除成功");
            loadTeachers();
        } catch (SQLException e) {
            SwingUtil.error(this, "操作失败：" + e.getMessage());
        }
    }

    /* ============================ 课程管理 ============================ */

    private JComponent buildCoursePanel() throws SQLException {
        courseTable = SwingUtil.readOnlyTable(new String[]{"课程编号", "课程名称",
                "学分", "学时", "性质", "平时权重", "学期", "任课教师"});
        JToolBar bar = toolbar();
        bar.add(SwingUtil.button("新增课程", e -> addCourse()));
        bar.add(SwingUtil.button("修改课程", e -> editCourse()));
        bar.add(SwingUtil.button("删除课程", e -> deleteCourse()));
        loadCourses();
        return withToolbar(null, bar, new JScrollPane(courseTable),
                "提示：总评 = 平时×权重 + 期末×(1-权重)；已录成绩的课程不能删除。");
    }

    private void loadCourses() {
        try {
            List<Course> list = service.courses();
            Object[][] rows = new Object[list.size()][];
            for (int i = 0; i < list.size(); i++) {
                Course c = list.get(i);
                rows[i] = new Object[]{c.getCourseNo(), c.getName(),
                        c.getCredit() == null ? "" : c.getCredit().toPlainString(),
                        c.getHours(),
                        c.getType(),
                        c.getRegularRatio() == null ? "0.30" : c.getRegularRatio().toPlainString(),
                        c.getTerm(),
                        c.getTeacherName() == null ? "暂不安排" : c.getTeacherName()};
            }
            SwingUtil.fillTable(courseTable, rows);
            SwingUtil.fitColumns(courseTable, new int[]{110, 200, 70, 70, 80, 90, 120, 110});
        } catch (SQLException e) {
            SwingUtil.showException(this, "加载课程", e);
        }
    }

    private Course courseForm(boolean isNew) throws SQLException {
        Course current = isNew ? null : selectedCourse();
        if (!isNew && current == null) return null;

        teacherByNo = new LinkedHashMap<>();
        for (Teacher t : service.allTeachers()) teacherByNo.put(t.getTeacherNo(), t);
        List<Object> options = new ArrayList<>();
        options.add(null);
        options.addAll(teacherByNo.values());

        EntityFormDialog d = new EntityFormDialog(this, isNew ? "新增课程" : "修改课程",
                Arrays.asList(
                        isNew ? Field.text("课程编号", "") : Field.readonly("课程编号", current.getCourseNo()),
                        Field.text("课程名称", current == null ? "" : current.getName()),
                        Field.text("学分", current == null ? "2.0" : current.getCredit().toPlainString()),
                        Field.text("学时", current == null ? "32" : String.valueOf(current.getHours())),
                        Field.combo("课程性质", current == null ? "必修" : current.getType(),
                                new String[]{"必修", "选修"}, null),
                        Field.text("平时权重(0-1)", current == null ? "0.30"
                                : current.getRegularRatio().toPlainString()),
                        Field.text("开课学期", current == null ? "" : current.getTerm()),
                        Field.combo("任课教师",
                                current == null ? null : teacherByNo.get(current.getTeacherNo()),
                                options.toArray(),
                                t -> t == null ? "暂不安排"
                                        : ((Teacher) t).getName() + "（" + ((Teacher) t).getTeacherNo() + "）")));
        d.setVisible(true);
        if (!d.isConfirmed()) return null;

        Course c = new Course();
        c.setCourseNo(d.text(0));
        c.setName(d.text(1));
        try {
            c.setCredit(new BigDecimal(d.text(2)));
            c.setHours(Integer.parseInt(d.text(3)));
            c.setRegularRatio(new BigDecimal(d.text(5)));
            double ratio = c.getRegularRatio().doubleValue();
            if (ratio < 0 || ratio > 1) {
                SwingUtil.error(this, "平时权重必须在 0-1 之间");
                return null;
            }
        } catch (NumberFormatException e) {
            SwingUtil.error(this, "学分 / 学时 / 权重必须是数字（权重 0-1，如 0.30）");
            return null;
        }
        c.setType(d.text(4));
        c.setTerm(d.text(6));
        Object t = d.value(7);
        c.setTeacherId(t instanceof Teacher ? ((Teacher) t).getId() : null);

        String err = require(new String[][]{{"课程编号", c.getCourseNo()},
                {"课程名称", c.getName()}, {"开课学期", c.getTerm()}});
        if (err != null) {
            SwingUtil.error(this, err);
            return null;
        }
        return c;
    }

    private Course selectedCourse() {
        int row = courseTable.getSelectedRow();
        if (row < 0) {
            SwingUtil.info(this, "请先在表格中选择一门课程");
            return null;
        }
        /* 直接按课程编号从数据库取完整记录：不从表格行重建课程对象，
           避免按教师姓名反查任课教师时，两个教师同名会绑错 */
        try {
            return new com.ssms.dao.CourseDao().findByNo(cell(courseTable, row, 0));
        } catch (SQLException e) {
            SwingUtil.showException(this, "读取课程", e);
            return null;
        }
    }

    private void addCourse() {
        try {
            Course c = courseForm(true);
            if (c == null) return;
            String err = service.addCourse(c, user.getUsername());
            if (err != null) { SwingUtil.error(this, err); return; }
            SwingUtil.info(this, "新增成功");
            loadCourses();
        } catch (SQLException e) {
            SwingUtil.error(this, "操作失败：" + e.getMessage());
        }
    }

    private void editCourse() {
        try {
            Course c = courseForm(false);
            if (c == null) return;
            service.updateCourse(c, user.getUsername());
            SwingUtil.info(this, "修改成功");
            loadCourses();
        } catch (SQLException e) {
            SwingUtil.error(this, "操作失败：" + e.getMessage());
        }
    }

    private void deleteCourse() {
        try {
            int row = courseTable.getSelectedRow();
            if (row < 0) {
                SwingUtil.info(this, "请先在表格中选择一门课程");
                return;
            }
            String no = cell(courseTable, row, 0);
            String name = cell(courseTable, row, 1);
            if (!SwingUtil.confirm(this, "确定删除课程 " + no + " " + name + " 吗？")) return;
            String err = service.deleteCourse(no, user.getUsername());
            if (err != null) { SwingUtil.error(this, err); return; }
            SwingUtil.info(this, "删除成功");
            loadCourses();
        } catch (SQLException e) {
            SwingUtil.error(this, "操作失败：" + e.getMessage());
        }
    }

    /* ============================ 班级管理 ============================ */

    private JComponent buildClassPanel() throws SQLException {
        classTable = SwingUtil.readOnlyTable(
                new String[]{"班级", "年级", "专业", "班主任", "学生数",
                        "课程门数", "平均分", "最高分", "最低分"});
        JToolBar bar = toolbar();
        bar.add(SwingUtil.button("新增班级", e -> addClass()));
        bar.add(SwingUtil.button("修改班级", e -> editClass()));
        bar.add(SwingUtil.button("重命名班级", e -> renameClass()));
        bar.add(SwingUtil.button("删除班级", e -> deleteClass()));
        bar.add(SwingUtil.button("查看班级学生", e -> showClassStudents()));
        loadClasses();
        return withToolbar(null, bar, new JScrollPane(classTable),
                "说明：班级是独立实体（年级 / 专业 / 班主任）；班内仍有学生时不能删除；"
                        + "重命名班级会同步更新全部学生档案。");
    }

    private void loadClasses() {
        try {
            List<ClassInfo> list = service.classes();
            Map<String, com.ssms.model.ClassStat> stats = new LinkedHashMap<>();
            for (com.ssms.model.ClassStat cs : service.classStats()) {
                stats.put(cs.getName(), cs);
            }
            Object[][] rows = new Object[list.size()][];
            for (int i = 0; i < list.size(); i++) {
                ClassInfo c = list.get(i);
                com.ssms.model.ClassStat cs = stats.get(c.getName());
                rows[i] = new Object[]{c.getName(), c.getGrade(), c.getMajor(),
                        c.getHeadTeacherName() == null ? "-" : c.getHeadTeacherName(),
                        cs == null ? 0 : cs.getStudents(),
                        cs == null ? 0 : cs.getCourses(),
                        cs == null || cs.getAverage() == 0 ? "-" : String.format("%.1f", cs.getAverage()),
                        cs == null || cs.getMax() == 0 ? "-" : String.format("%.1f", cs.getMax()),
                        cs == null || cs.getMin() == 0 ? "-" : String.format("%.1f", cs.getMin())};
            }
            SwingUtil.fillTable(classTable, rows);
            SwingUtil.fitColumns(classTable, new int[]{110, 90, 190, 90, 80, 90, 80, 80, 80});
        } catch (SQLException e) {
            SwingUtil.showException(this, "加载班级", e);
        }
    }

    private ClassInfo selectedClass() {
        int row = classTable.getSelectedRow();
        if (row < 0) {
            SwingUtil.info(this, "请先在表格中选择一个班级");
            return null;
        }
        String name = cell(classTable, row, 0);
        try {
            for (ClassInfo c : service.classes()) {
                if (c.getName().equals(name)) return c;
            }
        } catch (SQLException e) {
            SwingUtil.error(this, e.getMessage());
        }
        return null;
    }

    private void addClass() {
        try {
            List<Teacher> teachers = service.allTeachers();
            EntityFormDialog d = new EntityFormDialog(this, "新增班级", Arrays.asList(
                    Field.text("班级名称", ""),
                    Field.text("年级", "2022级"),
                    Field.text("专业", "信息管理与信息系统"),
                    Field.combo("班主任", null, optionsOf(teachers),
                            t -> t == null ? "暂不安排"
                                    : ((Teacher) t).getName() + "（" + ((Teacher) t).getTeacherNo() + "）")));
            d.setVisible(true);
            if (!d.isConfirmed()) return;
            ClassInfo c = new ClassInfo(d.text(0), d.text(1), d.text(2));
            Object t = d.value(3);
            c.setHeadTeacherId(t instanceof Teacher ? ((Teacher) t).getId() : null);
            String err = require(new String[][]{{"班级名称", c.getName()},
                    {"年级", c.getGrade()}, {"专业", c.getMajor()}});
            if (err != null) { SwingUtil.error(this, err); return; }
            err = service.addClass(c, user.getUsername());
            if (err != null) { SwingUtil.error(this, err); return; }
            SwingUtil.info(this, "新增成功");
            loadClasses();
            refreshClassFilter();
        } catch (SQLException e) {
            SwingUtil.error(this, "操作失败：" + e.getMessage());
        }
    }

    private void editClass() {
        try {
            ClassInfo c = selectedClass();
            if (c == null) return;
            List<Teacher> teachers = service.allTeachers();
            Teacher currentHead = null;
            for (Teacher t : teachers) {
                if (c.getHeadTeacherId() != null && c.getHeadTeacherId().equals(t.getId())) {
                    currentHead = t;
                }
            }
            EntityFormDialog d = new EntityFormDialog(this, "修改班级（" + c.getName() + "）",
                    Arrays.asList(
                            Field.readonly("班级名称", c.getName()),
                            Field.text("年级", c.getGrade()),
                            Field.text("专业", c.getMajor()),
                            Field.combo("班主任", currentHead, optionsOf(teachers),
                                    t -> t == null ? "暂不安排"
                                            : ((Teacher) t).getName() + "（" + ((Teacher) t).getTeacherNo() + "）")));
            d.setVisible(true);
            if (!d.isConfirmed()) return;
            c.setGrade(d.text(1));
            c.setMajor(d.text(2));
            Object t = d.value(3);
            c.setHeadTeacherId(t instanceof Teacher ? ((Teacher) t).getId() : null);
            service.updateClass(c, user.getUsername());
            SwingUtil.info(this, "修改成功");
            loadClasses();
        } catch (SQLException e) {
            SwingUtil.error(this, "操作失败：" + e.getMessage());
        }
    }

    private Object[] optionsOf(List<Teacher> teachers) {
        List<Object> options = new ArrayList<>();
        options.add(null);
        options.addAll(teachers);
        return options.toArray();
    }

    private void renameClass() {
        try {
            ClassInfo c = selectedClass();
            if (c == null) return;
            String newName = (String) JOptionPane.showInputDialog(this,
                    "请输入新的班级名称（原名称：" + c.getName() + "）：", "重命名班级",
                    JOptionPane.PLAIN_MESSAGE, null, null, c.getName());
            if (newName == null) return;
            String err = service.renameClass(c.getId(), newName, user.getUsername());
            if (err != null) { SwingUtil.error(this, err); return; }
            SwingUtil.info(this, "重命名成功，该班全部学生的班级信息已同步更新");
            loadClasses();
            refreshClassFilter();
            loadStudents();
        } catch (SQLException e) {
            SwingUtil.error(this, "操作失败：" + e.getMessage());
        }
    }

    private void deleteClass() {
        try {
            ClassInfo c = selectedClass();
            if (c == null) return;
            if (!SwingUtil.confirm(this, "确定删除班级 " + c.getName() + " 吗？")) return;
            String err = service.deleteClass(c.getId(), user.getUsername());
            if (err != null) { SwingUtil.error(this, err); return; }
            SwingUtil.info(this, "删除成功");
            loadClasses();
            refreshClassFilter();
        } catch (SQLException e) {
            SwingUtil.error(this, "操作失败：" + e.getMessage());
        }
    }

    private void showClassStudents() {
        ClassInfo c = selectedClass();
        if (c == null) return;
        selectPage(0);
        stuClassBox.setSelectedItem(c.getName());
        loadStudents();
    }

    /* ============================ 账号管理 ============================ */

    private JComponent buildAccountPanel() throws SQLException {
        accountTable = SwingUtil.readOnlyTable(
                new String[]{"登录名", "角色", "关联学号/工号", "状态", "创建时间"});
        accountTable.setDefaultRenderer(Object.class, new StatusRenderer());
        JToolBar bar = toolbar();
        bar.add(SwingUtil.button("重置密码", e -> resetPassword()));
        bar.add(SwingUtil.button("启用 / 停用", e -> toggleAccount()));
        bar.add(SwingUtil.button("删除账号", e -> deleteAccount()));
        loadAccounts();
        return withToolbar(null, bar, new JScrollPane(accountTable),
                "提示：重置后密码为 " + AdminService.INIT_PASSWORD
                        + "；内置管理员 admin 与当前登录账号不允许停用或删除。");
    }

    private void loadAccounts() {
        try {
            List<User> list = service.accounts();
            Object[][] rows = new Object[list.size()][];
            for (int i = 0; i < list.size(); i++) {
                User u = list.get(i);
                rows[i] = new Object[]{u.getUsername(), u.getRoleName(),
                        u.getRefNo() == null ? "-" : u.getRefNo(),
                        Integer.valueOf(1).equals(u.getStatus()) ? "启用" : "停用",
                        u.getCreatedAt()};
            }
            SwingUtil.fillTable(accountTable, rows);
            SwingUtil.fitColumns(accountTable, new int[]{150, 90, 130, 80, 160});
        } catch (SQLException e) {
            SwingUtil.showException(this, "加载账号", e);
        }
    }

    private class StatusRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                      boolean foc, int row, int col) {
            Component comp = super.getTableCellRendererComponent(t, v, sel, foc, row, col);
            setHorizontalAlignment(CENTER);
            if (col == 3 && !sel) {
                comp.setForeground("启用".equals(v) ? OK_FG : STOP_FG);
                comp.setFont(comp.getFont().deriveFont(Font.BOLD));
            }
            return comp;
        }
    }

    private String selectedAccount() {
        int row = accountTable.getSelectedRow();
        if (row < 0) {
            SwingUtil.info(this, "请先在表格中选择一个账号");
            return null;
        }
        return cell(accountTable, row, 0);
    }

    private boolean isProtected(String username) {
        if (AdminService.SUPER_ADMIN.equals(username)) {
            SwingUtil.info(this, "内置管理员账号不允许停用或删除");
            return true;
        }
        if (username.equals(user.getUsername())) {
            SwingUtil.info(this, "不能对当前登录的账号执行该操作");
            return true;
        }
        return false;
    }

    private void resetPassword() {
        String name = selectedAccount();
        if (name == null) return;
        if (!SwingUtil.confirm(this, "确定把账号 " + name + " 的密码重置为 "
                + AdminService.INIT_PASSWORD + " 吗？")) return;
        try {
            service.resetPassword(name, user.getUsername());
            SwingUtil.info(this, "密码已重置");
        } catch (SQLException e) {
            SwingUtil.error(this, "操作失败：" + e.getMessage());
        }
    }

    private void toggleAccount() {
        String name = selectedAccount();
        if (name == null || isProtected(name)) return;
        boolean enabled = "启用".equals(cell(accountTable, accountTable.getSelectedRow(), 3));
        String action = enabled ? "停用" : "启用";
        if (!SwingUtil.confirm(this, "确定" + action + "账号 " + name + " 吗？")) return;
        try {
            service.toggleAccount(name, !enabled, user.getUsername());
            loadAccounts();
        } catch (SQLException e) {
            SwingUtil.error(this, "操作失败：" + e.getMessage());
        }
    }

    private void deleteAccount() {
        String name = selectedAccount();
        if (name == null || isProtected(name)) return;
        if (!SwingUtil.confirm(this, "确定删除账号 " + name + " 吗？删除后该用户将无法登录。")) return;
        try {
            service.deleteAccount(name, user.getUsername());
            loadAccounts();
        } catch (SQLException e) {
            SwingUtil.error(this, "操作失败：" + e.getMessage());
        }
    }

    /* ============================ 操作日志 ============================ */

    private JComponent buildLogPanel() {
        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setFont(SwingUtil.FONT);
        logArea.setForeground(Theme.TEXT);
        logArea.setBackground(Theme.PANEL_2);
        logArea.setCaretColor(Theme.TEXT);
        logArea.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        JToolBar bar = toolbar();
        bar.add(SwingUtil.button("刷新", e -> loadLog()));
        bar.add(SwingUtil.button("清空日志", e -> {
            if (SwingUtil.confirm(this, "确定清空全部操作日志吗？")) {
                com.ssms.util.LogUtil.clear(user.getUsername());
                loadLog();
            }
        }));
        loadLog();
        return withToolbar(null, bar, new JScrollPane(logArea),
                "说明：系统自动记录登录、成绩录入、数据变更等关键操作，日志保存在程序目录的 logs/operation.log。"
                        + "成绩级变更另见“成绩审计”页（数据库留痕）。");
    }

    private void loadLog() {
        String text = service.readLog();
        logArea.setText(text);
        logArea.setCaretPosition(text.length());
    }

    /* ============================ 学业预警 ============================ */

    private JComponent buildWarningPanel() throws SQLException {
        warnTable = SwingUtil.readOnlyTable(
                new String[]{"学号", "姓名", "班级", "未通过门数", "未通过课程明细", "预警等级"});
        warnTable.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                          boolean foc, int row, int col) {
                Component comp = super.getTableCellRendererComponent(t, v, sel, foc, row, col);
                setHorizontalAlignment(col == 4 ? LEFT : CENTER);
                if (col == 5 && !sel) {
                    boolean red = "红色预警".equals(v);
                    comp.setForeground(red ? STOP_FG : Theme.ORANGE);
                    comp.setFont(comp.getFont().deriveFont(Font.BOLD));
                }
                return comp;
            }
        });
        JToolBar bar = toolbar();
        bar.add(SwingUtil.button("刷新", e -> loadWarnings()));
        bar.add(SwingUtil.button("导出 Excel", e -> exportWarnings()));
        loadWarnings();
        return withToolbar(null, bar, new JScrollPane(warnTable),
                "说明：红色预警 = 尚未通过课程 ≥ 2 门；学业提示 = 尚未通过 1 门。"
                        + "补考通过后自动从名单中消除。");
    }

    private void loadWarnings() {
        try {
            List<Object[]> rows = service.warningList();
            Object[][] data = new Object[rows.size()][];
            for (int i = 0; i < rows.size(); i++) {
                data[i] = new Object[]{rows.get(i)[0], rows.get(i)[1], rows.get(i)[2],
                        rows.get(i)[3], rows.get(i)[4], rows.get(i)[5]};
            }
            SwingUtil.fillTable(warnTable, data);
            SwingUtil.fitColumns(warnTable, new int[]{130, 100, 110, 100, 420, 100});
            warnTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        } catch (SQLException e) {
            SwingUtil.showException(this, "加载学业预警", e);
        }
    }

    private void exportWarnings() {
        try {
            JFileChooser chooser = new JFileChooser();
            chooser.setSelectedFile(new File("学业预警名单.xlsx"));
            if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
            List<Object[]> rows = service.warningList();
            java.util.List<java.util.List<Object>> data = new ArrayList<>();
            data.add(java.util.Arrays.asList("学号", "姓名", "班级", "未通过门数", "课程明细", "预警等级"));
            for (Object[] r : rows) {
                data.add(java.util.Arrays.asList(r[0], r[1], r[2], r[3], r[4], r[5]));
            }
            new com.ssms.util.SimpleExcel().write(data, chooser.getSelectedFile());
            com.ssms.util.LogUtil.log(user.getUsername(), "导出预警名单",
                    chooser.getSelectedFile().getName());
            SwingUtil.info(this, "已导出 " + rows.size() + " 条预警记录");
        } catch (Exception e) {
            SwingUtil.error(this, "导出失败：" + e.getMessage());
        }
    }

    /* ============================ 成绩审计 ============================ */

    private JComponent buildAuditPanel() {
        auditTable = SwingUtil.readOnlyTable(new String[]{"变更时间", "操作人", "动作",
                "学号", "学生", "课程", "学期", "变更前", "变更后"});
        JTextField operatorField = new JTextField(10);
        operatorField.setFont(SwingUtil.FONT);

        JPanel filter = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filter.add(label("操作人（留空查全部）："));
        filter.add(operatorField);
        filter.add(SwingUtil.button("查 询", e -> loadAudit(operatorField.getText().trim())));

        JToolBar bar = toolbar();
        bar.add(SwingUtil.button("刷新", e -> loadAudit(operatorField.getText().trim())));

        auditTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        JScrollPane auditScroll = new JScrollPane(auditTable);
        auditScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        loadAudit(null);
        return withToolbar(filter, bar, auditScroll,
                "说明：教师对成绩的每次录入 / 修改 / 删除都会在此留痕（变更前 → 变更后），最多显示最近 200 条。");
    }

    private void loadAudit(String operator) {
        try {
            List<ScoreLog> list = service.auditLog(operator, 200);
            Object[][] rows = new Object[list.size()][];
            for (int i = 0; i < list.size(); i++) {
                ScoreLog lg = list.get(i);
                rows[i] = new Object[]{lg.getChangeTime(), lg.getOperator(), lg.getAction(),
                        lg.getStudentNo(), lg.getStudentName(), lg.getCourseName(),
                        lg.getTerm(), lg.getOldValue(), lg.getNewValue()};
            }
            SwingUtil.fillTable(auditTable, rows);
            SwingUtil.fitColumns(auditTable, new int[]{150, 100, 70, 125, 90, 170, 115, 260, 260});
        } catch (SQLException e) {
            SwingUtil.showException(this, "加载审计记录", e);
        }
    }

    /* ============================ 数据总览 ============================ */

    private JComponent buildOverviewPanel() throws SQLException {
        overviewBody = new JPanel(new BorderLayout(0, 10));
        JToolBar bar = toolbar();
        bar.add(SwingUtil.button("刷新", e -> refreshOverview()));
        bar.add(SwingUtil.button("全库备份（Excel）", e -> doBackup()));
        refreshOverview();
        return withToolbar(null, bar, overviewBody, null);
    }

    private void refreshOverview() {
        try {
            Map<String, Integer> counts = service.overview();
            List<Object[]> warnings = service.warningList();

            JPanel cards = new JPanel(new GridLayout(2, 4, 10, 10));
            int idx = 0;
            Theme.IconKind[] kinds = {Theme.IconKind.USERS, Theme.IconKind.TABLE,
                    Theme.IconKind.USER, Theme.IconKind.BOOK, Theme.IconKind.DOC,
                    Theme.IconKind.DB, Theme.IconKind.SHIELD};
            Color[] colors = {Theme.CYAN, Theme.PURPLE, Theme.ORANGE, Theme.GREEN,
                    Theme.ACCENT_HL, Theme.PURPLE, Theme.ORANGE};
            for (Map.Entry<String, Integer> e : counts.entrySet()) {
                cards.add(kpiCard(e.getKey(), String.valueOf(e.getValue()),
                        kinds[idx % kinds.length], colors[idx % colors.length]));
                idx++;
            }
            cards.add(kpiCard("学业预警人数", String.valueOf(warnings.size()),
                    Theme.IconKind.QUERY, Theme.RED));

            JPanel charts = new JPanel(new GridLayout(1, 2, 10, 10));
            charts.add(ChartUtil.wrap(ChartUtil.comparisonBarChart(
                    service.classAverages(), "各班级总平均分（按总评）", "班级")));
            charts.add(ChartUtil.wrap(ChartUtil.pieChart(service.roleCounts(), "账号角色分布")));

            overviewBody.removeAll();
            overviewBody.add(cards, BorderLayout.NORTH);
            overviewBody.add(charts, BorderLayout.CENTER);
            overviewBody.revalidate();
            overviewBody.repaint();
        } catch (SQLException e) {
            SwingUtil.error(this, "加载数据总览失败：" + e.getMessage());
        }
    }

    private void doBackup() {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("ssms全库备份_"
                + java.time.LocalDate.now() + ".xlsx"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            service.backup(chooser.getSelectedFile(), user.getUsername());
            SwingUtil.info(this, "全库备份完成（8 张表 → 8 个 Sheet）：\n"
                    + chooser.getSelectedFile().getAbsolutePath());
        } catch (Exception e) {
            SwingUtil.error(this, "备份失败：" + e.getMessage());
        }
    }

    private JComponent kpiCard(String name, String value, Theme.IconKind kind, Color color) {
        return Theme.statCard(name, kind, color).setValueChain(value);
    }

    /* ============================ 公共小工具 ============================ */

    private JToolBar toolbar() {
        return SwingUtil.toolbar();
    }

    private JLabel label(String text) {
        JLabel lb = new JLabel(text);
        lb.setFont(SwingUtil.FONT);
        return lb;
    }

    private JComponent withToolbar(JComponent filter, JToolBar bar, JComponent center, String hint) {
        JPanel top = new JPanel(new BorderLayout(0, 4));
        bar.setBorder(BorderFactory.createEmptyBorder(8, 10, 4, 10));
        top.add(bar, BorderLayout.NORTH);
        if (filter != null) {
            filter.setBorder(BorderFactory.createEmptyBorder(2, 10, 4, 10));
            top.add(filter, BorderLayout.CENTER);
        }
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setBorder(BorderFactory.createEmptyBorder(4, 10, 8, 10));
        p.add(top, BorderLayout.NORTH);
        p.add(center, BorderLayout.CENTER);
        if (hint != null) {
            JLabel lb = label(hint);
            lb.setForeground(Color.GRAY);
            p.add(lb, BorderLayout.SOUTH);
        }
        return p;
    }

    private String cell(JTable table, int row, int col) {
        Object v = table.getModel().getValueAt(row, col);
        return v == null ? "" : v.toString();
    }

    private String require(String[][] items) {
        for (String[] item : items) {
            if (item[1] == null || item[1].trim().isEmpty()) {
                return item[0] + "不能为空";
            }
        }
        return null;
    }
}
