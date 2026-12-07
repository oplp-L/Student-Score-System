package com.ssms.service;

import com.ssms.dao.ClassDao;
import com.ssms.dao.CourseDao;
import com.ssms.dao.ScoreDao;
import com.ssms.dao.ScoreLogDao;
import com.ssms.dao.ScDao;
import com.ssms.dao.StudentDao;
import com.ssms.dao.TeacherDao;
import com.ssms.dao.UserDao;
import com.ssms.model.ClassInfo;
import com.ssms.model.Course;
import com.ssms.model.ScoreLog;
import com.ssms.model.Student;
import com.ssms.model.Teacher;
import com.ssms.model.User;
import com.ssms.util.DBUtil;
import com.ssms.util.LogUtil;
import com.ssms.util.SecurityUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.File;
import java.io.FileOutputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理员端业务 v2.0：基础数据管理（含班级实体）、学业预警名单、
 * 成绩变更审计、全库备份、数据总览。
 */
public class AdminService {

    public static final String INIT_PASSWORD = "123456";
    public static final String SUPER_ADMIN = "admin";

    private final StudentDao studentDao = new StudentDao();
    private final TeacherDao teacherDao = new TeacherDao();
    private final CourseDao  courseDao  = new CourseDao();
    private final ClassDao   classDao   = new ClassDao();
    private final UserDao    userDao    = new UserDao();
    private final ScoreDao   scoreDao   = new ScoreDao();
    private final ScoreLogDao scoreLogDao = new ScoreLogDao();
    private final ScDao scDao = new ScDao();

    // ------------------------------ 学生 ------------------------------

    public List<Student> students(Integer classId, String status, String keyword)
            throws SQLException {
        return studentDao.find(classId, status, keyword);
    }

    public String addStudent(Student s, String operator) throws SQLException {
        if (studentDao.findByNo(s.getStudentNo()) != null) {
            return "学号已存在：" + s.getStudentNo();
        }
        if (userDao.findByUsername(s.getStudentNo()) != null) {
            return "该学号已被其他账号占用：" + s.getStudentNo();
        }
        studentDao.insert(s);
        userDao.insert(s.getStudentNo(), SecurityUtil.sha256(INIT_PASSWORD),
                User.ROLE_STUDENT, s.getStudentNo());
        LogUtil.log(operator, "新增学生", s.getStudentNo() + " " + s.getName()
                + "（同时开通账号，初始密码 " + INIT_PASSWORD + "）");
        return null;
    }

    public void updateStudent(Student s, String operator) throws SQLException {
        studentDao.update(s);
        LogUtil.log(operator, "修改学生", s.getStudentNo() + " " + s.getName());
    }

    /** 删除学生：事务级联（成绩 → 选课 → 档案 → 账号） */
    public String deleteStudent(String studentNo, String operator) throws SQLException {
        Student st = studentDao.findByNo(studentNo);
        if (st == null) return "学生不存在：" + studentNo;
        Connection c = null;
        try {
            c = DBUtil.getConnection();
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM score_log WHERE score_id IN " +
                    "(SELECT id FROM score WHERE student_id = ?)")) {
                ps.setInt(1, st.getId());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM score WHERE student_id = ?")) {
                ps.setInt(1, st.getId());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM sc WHERE student_id = ?")) {
                ps.setInt(1, st.getId());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM student WHERE id = ?")) {
                ps.setInt(1, st.getId());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM `user` WHERE username = ?")) {
                ps.setString(1, studentNo);
                ps.executeUpdate();
            }
            c.commit();
            LogUtil.log(operator, "删除学生", studentNo + " " + st.getName() + "（含成绩/选课/账号）");
            return null;
        } catch (SQLException e) {
            if (c != null) c.rollback();
            throw e;
        } finally {
            if (c != null) { c.setAutoCommit(true); c.close(); }
        }
    }

    // ------------------------------ 班级 ------------------------------

    public List<ClassInfo> classes() throws SQLException {
        return classDao.findAll();
    }

    public String addClass(ClassInfo c, String operator) throws SQLException {
        if (classDao.findByName(c.getName()) != null) {
            return "班级名称已存在：" + c.getName();
        }
        classDao.insert(c);
        LogUtil.log(operator, "新增班级", c.getName() + "（" + c.getGrade() + " " + c.getMajor() + "）");
        return null;
    }

    public void updateClass(ClassInfo c, String operator) throws SQLException {
        classDao.update(c);
        LogUtil.log(operator, "修改班级", c.getName());
    }

    public String deleteClass(int classId, String operator) throws SQLException {
        ClassInfo c = classDao.findById(classId);
        if (c == null) return "班级不存在";
        if (classDao.deleteIfEmpty(classId) < 0) {
            return "班级 " + c.getName() + " 内仍有学生，请先转移或删除学生";
        }
        LogUtil.log(operator, "删除班级", c.getName());
        return null;
    }

    public String renameClass(int classId, String newName, String operator) throws SQLException {
        String name = newName == null ? "" : newName.trim();
        if (name.isEmpty()) return "新班级名称不能为空";
        ClassInfo old = classDao.findById(classId);
        if (old == null) return "班级不存在";
        if (name.equals(old.getName())) return "新名称与原名称相同";
        if (classDao.findByName(name) != null) return "班级 " + name + " 已存在";
        studentDao.renameClass(classId, name);
        LogUtil.log(operator, "重命名班级", old.getName() + " -> " + name);
        return null;
    }

    // ------------------------------ 教师 ------------------------------

    public List<Teacher> teachers(String keyword) throws SQLException {
        return teacherDao.find(keyword);
    }

    public String addTeacher(Teacher t, String operator) throws SQLException {
        if (teacherDao.findByNo(t.getTeacherNo()) != null) {
            return "工号已存在：" + t.getTeacherNo();
        }
        if (userDao.findByUsername(t.getTeacherNo()) != null) {
            return "该工号已被其他账号占用：" + t.getTeacherNo();
        }
        teacherDao.insert(t);
        userDao.insert(t.getTeacherNo(), SecurityUtil.sha256(INIT_PASSWORD),
                User.ROLE_TEACHER, t.getTeacherNo());
        LogUtil.log(operator, "新增教师", t.getTeacherNo() + " " + t.getName());
        return null;
    }

    public void updateTeacher(Teacher t, String operator) throws SQLException {
        teacherDao.update(t);
        LogUtil.log(operator, "修改教师", t.getTeacherNo() + " " + t.getName());
    }

    public String deleteTeacher(String teacherNo, String operator) throws SQLException {
        Teacher t = teacherDao.findByNo(teacherNo);
        if (t == null) return "教师不存在：" + teacherNo;
        for (Course co : courseDao.findAll()) {
            if (Integer.valueOf(t.getId()).equals(co.getTeacherId())) {
                return "教师 " + t.getName() + " 仍担任课程“" + co.getName() + "”，请先调整任课教师";
            }
        }
        teacherDao.deleteByNo(teacherNo);
        userDao.deleteByUsername(teacherNo);
        LogUtil.log(operator, "删除教师", teacherNo + " " + t.getName());
        return null;
    }

    public List<Teacher> allTeachers() throws SQLException {
        return teacherDao.find(null);
    }

    // ------------------------------ 课程 ------------------------------

    public List<Course> courses() throws SQLException {
        return courseDao.findAll();
    }

    public String addCourse(Course co, String operator) throws SQLException {
        if (courseDao.findByNo(co.getCourseNo()) != null) {
            return "课程编号已存在：" + co.getCourseNo();
        }
        if (co.getCredit() == null || co.getCredit().doubleValue() <= 0
                || co.getCredit().doubleValue() > 20) {
            return "学分必须是 0-20 之间的数值";
        }
        if (co.getRegularRatio() == null || co.getRegularRatio().doubleValue() < 0
                || co.getRegularRatio().doubleValue() > 1) {
            return "平时权重必须在 0-1 之间";
        }
        courseDao.insert(co);
        LogUtil.log(operator, "新增课程", co.getCourseNo() + " " + co.getName()
                + "（权重 " + co.getRegularRatio().toPlainString() + "）");
        return null;
    }

    public void updateCourse(Course co, String operator) throws SQLException {
        courseDao.update(co);
        LogUtil.log(operator, "修改课程", co.getCourseNo() + " " + co.getName());
    }

    public String deleteCourse(String courseNo, String operator) throws SQLException {
        Course co = courseDao.findByNo(courseNo);
        if (co == null) return "课程不存在：" + courseNo;
        List<com.ssms.model.Score> scores =
                scoreDao.findByCourseAndClass(co.getId(), co.getTerm(), null);
        if (!scores.isEmpty()) {
            return "课程已录入 " + scores.size() + " 条成绩，禁止删除";
        }
        courseDao.deleteByNo(courseNo);
        LogUtil.log(operator, "删除课程", courseNo + " " + co.getName());
        return null;
    }

    // ------------------------------ 账号 ------------------------------

    public List<User> accounts() throws SQLException {
        return userDao.findAll();
    }

    public void resetPassword(String username, String operator) throws SQLException {
        userDao.updatePassword(username, SecurityUtil.sha256(INIT_PASSWORD));
        LogUtil.log(operator, "重置密码", "账号 " + username + " 已重置为初始密码");
    }

    public void toggleAccount(String username, boolean enable, String operator) throws SQLException {
        userDao.updateStatus(username, enable ? 1 : 0);
        LogUtil.log(operator, enable ? "启用账号" : "停用账号", username);
    }

    public void deleteAccount(String username, String operator) throws SQLException {
        userDao.deleteByUsername(username);
        LogUtil.log(operator, "删除账号", username);
    }

    public Map<String, Integer> roleCounts() throws SQLException {
        return userDao.countByRole();
    }

    // ------------------------------ 学业预警 ------------------------------

    /**
     * 学业预警名单：期末总评 <60 且补考未通过的课程按学生汇总。
     * @return [学号, 姓名, 班级, 挂科门数, 课程明细, 等级]
     */
    public List<Object[]> warningList() throws SQLException {
        List<Object[]> rows = scoreDao.warningStats();
        for (Object[] r : rows) {
            int failed = (Integer) r[3];
            r[5] = failed >= 2 ? "红色预警" : "学业提示";
        }
        return rows;
    }

    // ------------------------------ 成绩审计 ------------------------------

    /** 成绩变更审计查询（按操作人过滤，最近 limit 条） */
    public List<ScoreLog> auditLog(String operator, int limit) throws SQLException {
        return scoreLogDao.findRecent(operator, limit);
    }

    // ------------------------------ 数据备份 ------------------------------

    /**
     * 全库备份：把 8 张表导出到一个 Excel 工作簿（每表一个 Sheet，含成绩审计表）。
     * 仅管理员可操作，备份完成写日志。
     */
    public void backup(File file, String operator) throws SQLException, java.io.IOException {
        try (Workbook wb = new XSSFWorkbook()) {
            dumpTable(wb, "user", "SELECT id,username,password_hash,role,ref_no,status FROM `user`");
            dumpTable(wb, "class", "SELECT id,name,grade,major,head_teacher FROM class");
            dumpTable(wb, "student", "SELECT id,student_no,name,gender,class_id,status,phone FROM student");
            dumpTable(wb, "teacher", "SELECT id,teacher_no,name,gender,title,phone FROM teacher");
            dumpTable(wb, "course", "SELECT id,course_no,name,credit,hours,type,regular_ratio,term,teacher_id FROM course");
            dumpTable(wb, "sc", "SELECT id,student_id,course_id,term FROM sc");
            dumpTable(wb, "score", "SELECT id,student_id,course_id,term,exam_type,regular,`final`,total FROM score");
            dumpTable(wb, "score_log", "SELECT id,score_id,operator,action,student_no,student_name,course_name,term,old_value,new_value,change_time FROM score_log");
            try (FileOutputStream os = new FileOutputStream(file)) {
                wb.write(os);
            }
        }
        LogUtil.log(operator, "数据备份", file.getName());
    }

    /** 把一条查询结果整体写入工作簿的一个 Sheet */
    private void dumpTable(Workbook wb, String sheetName, String sql) throws SQLException {
        Sheet sheet = wb.createSheet(sheetName);
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            java.sql.ResultSetMetaData meta = rs.getMetaData();
            int cols = meta.getColumnCount();
            Row head = sheet.createRow(0);
            for (int i = 1; i <= cols; i++) {
                head.createCell(i - 1).setCellValue(meta.getColumnLabel(i));
            }
            int r = 1;
            while (rs.next()) {
                Row row = sheet.createRow(r++);
                for (int i = 1; i <= cols; i++) {
                    Object v = rs.getObject(i);
                    if (v == null) {
                        row.createCell(i - 1).setBlank();
                    } else if (v instanceof Number) {
                        row.createCell(i - 1).setCellValue(((Number) v).doubleValue());
                    } else {
                        row.createCell(i - 1).setCellValue(v.toString());
                    }
                }
            }
        }
    }

    // ------------------------------ 日志与总览 ------------------------------

    /** 读取操作日志全文 */
    public String readLog() {
        return LogUtil.readAll();
    }

    /** 班级统计（人数 / 课程门数 / 平均分 / 最高分 / 最低分） */
    public List<com.ssms.model.ClassStat> classStats() throws SQLException {
        return studentDao.classStats();
    }

    // ------------------------------ 总览 ------------------------------

    /** 数据总览：各类记录数量 */
    public Map<String, Integer> overview() throws SQLException {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("学生数", studentDao.count());
        m.put("班级数", classDao.count());
        m.put("教师数", teacherDao.count());
        m.put("课程数", courseDao.count());
        m.put("选课数", scDao.count());
        m.put("成绩记录数", scoreDao.count());
        m.put("账号数", userDao.count());
        return m;
    }

    /** 各班级总平均分 */
    public Map<String, Double> classAverages() throws SQLException {
        return scoreDao.classAverages();
    }
}
