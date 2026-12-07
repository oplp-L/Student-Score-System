package com.ssms.dao;

import com.ssms.model.Course;
import com.ssms.util.DBUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 课程表（course）数据访问对象，联查教师表返回任课教师信息。
 */
public class CourseDao {

    /** 结果集 -> Course（含联查的教师工号与姓名） */
    private Course map(ResultSet rs) throws SQLException {
        Course co = new Course();
        co.setId(rs.getInt("id"));
        co.setCourseNo(rs.getString("course_no"));
        co.setName(rs.getString("name"));
        co.setCredit(rs.getBigDecimal("credit"));
        co.setHours(rs.getInt("hours"));
        co.setType(rs.getString("type"));
        co.setRegularRatio(rs.getBigDecimal("regular_ratio"));
        co.setTerm(rs.getString("term"));
        co.setTeacherId(rs.getObject("teacher_id") == null ? null : rs.getInt("teacher_id"));
        co.setTeacherNo(rs.getString("teacher_no2"));
        co.setTeacherName(rs.getString("teacher_name"));
        return co;
    }

    private static final String BASE_SQL =
            "SELECT c.*, t.teacher_no AS teacher_no2, t.name AS teacher_name " +
            "FROM course c LEFT JOIN teacher t ON c.teacher_id = t.id ";

    /** 全部课程列表（教师端"所有课程"页使用） */
    public List<Course> findAll() throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(BASE_SQL + "ORDER BY c.term, c.course_no");
             ResultSet rs = ps.executeQuery()) {
            List<Course> list = new ArrayList<>();
            while (rs.next()) list.add(map(rs));
            return list;
        }
    }

    /** 某教师的课程列表 */
    public List<Course> findByTeacherId(int teacherId) throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(BASE_SQL + "WHERE c.teacher_id = ? ORDER BY c.term, c.course_no")) {
            ps.setInt(1, teacherId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Course> list = new ArrayList<>();
                while (rs.next()) list.add(map(rs));
                return list;
            }
        }
    }

    /** 按主键查询 */
    public Course findById(int id) throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(BASE_SQL + "WHERE c.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** 按课程编号查询 */
    public Course findByNo(String courseNo) throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(BASE_SQL + "WHERE c.course_no = ?")) {
            ps.setString(1, courseNo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** 某学生有成绩记录的全部课程（学生端课程筛选下拉框） */
    public List<Course> findCoursesOfStudent(int studentId) throws SQLException {
        String sql = "SELECT DISTINCT c.id, c.course_no, c.name, c.credit, c.hours, c.type, " +
                     "c.regular_ratio, c.term, c.teacher_id, " +
                     "t.teacher_no AS teacher_no2, t.name AS teacher_name " +
                     "FROM score sc JOIN course c ON sc.course_id = c.id " +
                     "LEFT JOIN teacher t ON c.teacher_id = t.id " +
                     "WHERE sc.student_id = ? ORDER BY c.term DESC, c.course_no";
        List<Course> list = new ArrayList<>();
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        }
        return list;
    }

    /** 新增课程 */
    public int insert(Course co) throws SQLException {
        String sql = "INSERT INTO course(course_no,name,credit,hours,type,regular_ratio,term,teacher_id) " +
                     "VALUES(?,?,?,?,?,?,?,?)";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, co.getCourseNo());
            ps.setString(2, co.getName());
            ps.setBigDecimal(3, co.getCredit());
            ps.setInt(4, co.getHours() == null ? 32 : co.getHours());
            ps.setString(5, co.getType() == null ? "必修" : co.getType());
            ps.setBigDecimal(6, co.getRegularRatio() == null
                    ? new java.math.BigDecimal("0.30") : co.getRegularRatio());
            ps.setString(7, co.getTerm());
            if (co.getTeacherId() == null) ps.setNull(8, Types.INTEGER);
            else ps.setInt(8, co.getTeacherId());
            return ps.executeUpdate();
        }
    }

    /** 修改课程 */
    public int update(Course co) throws SQLException {
        String sql = "UPDATE course SET name=?,credit=?,hours=?,type=?,regular_ratio=?,term=?,teacher_id=? " +
                     "WHERE course_no=?";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, co.getName());
            ps.setBigDecimal(2, co.getCredit());
            ps.setInt(3, co.getHours() == null ? 32 : co.getHours());
            ps.setString(4, co.getType() == null ? "必修" : co.getType());
            ps.setBigDecimal(5, co.getRegularRatio() == null
                    ? new java.math.BigDecimal("0.30") : co.getRegularRatio());
            ps.setString(6, co.getTerm());
            if (co.getTeacherId() == null) ps.setNull(7, Types.INTEGER);
            else ps.setInt(7, co.getTeacherId());
            ps.setString(8, co.getCourseNo());
            return ps.executeUpdate();
        }
    }

    /** 按课程编号删除 */
    public int deleteByNo(String courseNo) throws SQLException {
        String sql = "DELETE FROM course WHERE course_no=?";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, courseNo);
            return ps.executeUpdate();
        }
    }

    /** 课程总数 */
    public int count() throws SQLException {
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM course")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    /** 全部学期名称（去重，供筛选下拉框使用） */
    public Set<String> allTerms() throws SQLException {
        Set<String> set = new LinkedHashSet<>();
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT DISTINCT term FROM course ORDER BY term DESC")) {
            while (rs.next()) set.add(rs.getString(1));
        }
        return set;
    }
}
