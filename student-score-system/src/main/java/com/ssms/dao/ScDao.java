package com.ssms.dao;

import com.ssms.model.Sc;
import com.ssms.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * 选课表（sc）数据访问对象，v2.0 新增。
 * 选课是成绩的前置：教师录入名单、学生成绩资格都来自这里。
 */
public class ScDao {

    private static final String JOIN_SQL =
            "SELECT sc.id, sc.student_id, sc.course_id, sc.term, sc.selected_at, " +
            "       s.student_no, s.name AS student_name, cl.name AS class_name, " +
            "       c.course_no, c.name AS course_name, c.credit, tt.name AS teacher_name, " +
            "       (SELECT total FROM score x WHERE x.student_id = sc.student_id " +
            "        AND x.course_id = sc.course_id AND x.term = sc.term " +
            "        AND x.exam_type = '期末' LIMIT 1) AS score " +
            "FROM sc sc " +
            "JOIN student s ON sc.student_id = s.id " +
            "JOIN class cl ON s.class_id = cl.id " +
            "JOIN course c ON sc.course_id = c.id " +
            "LEFT JOIN teacher tt ON c.teacher_id = tt.id ";

    private Sc map(ResultSet rs) throws SQLException {
        Sc o = new Sc();
        o.setId(rs.getInt("id"));
        o.setStudentId(rs.getInt("student_id"));
        o.setCourseId(rs.getInt("course_id"));
        o.setTerm(rs.getString("term"));
        java.sql.Timestamp t = rs.getTimestamp("selected_at");
        o.setSelectedAt(t == null ? "" :
                new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(t));
        o.setStudentNo(rs.getString("student_no"));
        o.setStudentName(rs.getString("student_name"));
        o.setClassName(rs.getString("class_name"));
        o.setCourseNo(rs.getString("course_no"));
        o.setCourseName(rs.getString("course_name"));
        o.setCredit(rs.getBigDecimal("credit"));
        o.setTeacherName(rs.getString("teacher_name"));
        o.setScore(rs.getBigDecimal("score"));
        return o;
    }

    /** 某课程某学期的选课名单（教师录入界面用） */
    public List<Sc> findByCourse(int courseId, String term) throws SQLException {
        String sql = JOIN_SQL + "WHERE sc.course_id = ? AND sc.term = ? ORDER BY s.student_no";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, courseId);
            ps.setString(2, term);
            try (ResultSet rs = ps.executeQuery()) {
                List<Sc> list = new ArrayList<>();
                while (rs.next()) list.add(map(rs));
                return list;
            }
        }
    }

    /** 学生本人的选课记录（学生端“我的选课”） */
    public List<Sc> findByStudent(int studentId) throws SQLException {
        String sql = JOIN_SQL + "WHERE sc.student_id = ? ORDER BY sc.term DESC, c.course_no";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Sc> list = new ArrayList<>();
                while (rs.next()) list.add(map(rs));
                return list;
            }
        }
    }

    /** 某学期学生可选（未选）的课程 */
    public List<com.ssms.model.Course> findSelectable(int studentId, String term)
            throws SQLException {
        String sql = "SELECT c.*, t.name AS teacher_name FROM course c " +
                     "LEFT JOIN teacher t ON c.teacher_id = t.id " +
                     "WHERE c.term = ? AND NOT EXISTS (" +
                     "  SELECT 1 FROM sc WHERE sc.student_id = ? AND sc.course_id = c.id AND sc.term = c.term" +
                     ") ORDER BY c.course_no";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, term);
            ps.setInt(2, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                List<com.ssms.model.Course> list = new ArrayList<>();
                while (rs.next()) {
                    com.ssms.model.Course co = new com.ssms.model.Course();
                    co.setId(rs.getInt("id"));
                    co.setCourseNo(rs.getString("course_no"));
                    co.setName(rs.getString("name"));
                    co.setCredit(rs.getBigDecimal("credit"));
                    co.setHours(rs.getInt("hours"));
                    co.setType(rs.getString("type"));
                    co.setRegularRatio(rs.getBigDecimal("regular_ratio"));
                    co.setTerm(rs.getString("term"));
                    co.setTeacherName(rs.getString("teacher_name"));
                    list.add(co);
                }
                return list;
            }
        }
    }

    /** 是否已存在选课记录 */
    public boolean exists(int studentId, int courseId, String term) throws SQLException {
        String sql = "SELECT 1 FROM sc WHERE student_id=? AND course_id=? AND term=?";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            ps.setInt(2, courseId);
            ps.setString(3, term);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** 选课 */
    public int insert(int studentId, int courseId, String term) throws SQLException {
        String sql = "INSERT INTO sc(student_id,course_id,term) VALUES(?,?,?)";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            ps.setInt(2, courseId);
            ps.setString(3, term);
            return ps.executeUpdate();
        }
    }

    /**
     * 退课：已有成绩记录（任一考试类型）时禁止退课，返回 false。
     */
    public boolean deleteIfNoScore(int studentId, int courseId, String term) throws SQLException {
        try (Connection c = DBUtil.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COUNT(*) FROM score WHERE student_id=? AND course_id=? AND term=?")) {
                ps.setInt(1, studentId);
                ps.setInt(2, courseId);
                ps.setString(3, term);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    if (rs.getInt(1) > 0) return false;   // 已有成绩，禁止退
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM sc WHERE student_id=? AND course_id=? AND term=?")) {
                ps.setInt(1, studentId);
                ps.setInt(2, courseId);
                ps.setString(3, term);
                return ps.executeUpdate() > 0;
            }
        }
    }

    /** 选课记录总数 */
    public int count() throws SQLException {
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM sc")) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
