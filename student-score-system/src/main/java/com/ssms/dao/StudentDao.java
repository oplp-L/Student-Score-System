package com.ssms.dao;

import com.ssms.model.ClassStat;
import com.ssms.model.Student;
import com.ssms.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 学生表（student）数据访问对象，v2.0：班级外键联查、学籍状态。
 */
public class StudentDao {

    private static final String BASE_SQL =
            "SELECT s.*, cl.name AS class_name, cl.major FROM student s " +
            "JOIN class cl ON s.class_id = cl.id ";

    private Student map(ResultSet rs) throws SQLException {
        Student s = new Student();
        s.setId(rs.getInt("id"));
        s.setStudentNo(rs.getString("student_no"));
        s.setName(rs.getString("name"));
        s.setGender(rs.getString("gender"));
        s.setClassId(rs.getInt("class_id"));
        s.setStatus(rs.getString("status"));
        s.setPhone(rs.getString("phone"));
        s.setClassName(rs.getString("class_name"));
        s.setMajor(rs.getString("major"));
        return s;
    }

    /** 按学号查询 */
    public Student findByNo(String studentNo) throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(BASE_SQL + "WHERE s.student_no = ?")) {
            ps.setString(1, studentNo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** 按主键查询 */
    public Student findById(int id) throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(BASE_SQL + "WHERE s.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** 按条件查询（班级 id / 学籍状态 / 关键字均可为 null 忽略） */
    public List<Student> find(Integer classId, String status, String keyword) throws SQLException {
        StringBuilder sql = new StringBuilder(BASE_SQL + "WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (classId != null) {
            sql.append(" AND s.class_id = ?");
            args.add(classId);
        }
        if (status != null && !status.isEmpty()) {
            sql.append(" AND s.status = ?");
            args.add(status);
        }
        if (keyword != null && !keyword.isEmpty()) {
            sql.append(" AND (s.student_no LIKE ? OR s.name LIKE ?)");
            String like = "%" + keyword + "%";
            args.add(like);
            args.add(like);
        }
        sql.append(" ORDER BY s.student_no");
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < args.size(); i++) ps.setObject(i + 1, args.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                List<Student> list = new ArrayList<>();
                while (rs.next()) list.add(map(rs));
                return list;
            }
        }
    }

    /** 新增学生 */
    public int insert(Student s) throws SQLException {
        String sql = "INSERT INTO student(student_no,name,gender,class_id,status,phone) " +
                     "VALUES(?,?,?,?,?,?)";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, s.getStudentNo());
            ps.setString(2, s.getName());
            ps.setString(3, s.getGender());
            ps.setInt(4, s.getClassId());
            ps.setString(5, s.getStatus() == null ? "在读" : s.getStatus());
            ps.setString(6, s.getPhone());
            return ps.executeUpdate();
        }
    }

    /** 修改学生 */
    public int update(Student s) throws SQLException {
        String sql = "UPDATE student SET name=?,gender=?,class_id=?,status=?,phone=? " +
                     "WHERE student_no=?";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, s.getName());
            ps.setString(2, s.getGender());
            ps.setInt(3, s.getClassId());
            ps.setString(4, s.getStatus());
            ps.setString(5, s.getPhone());
            ps.setString(6, s.getStudentNo());
            return ps.executeUpdate();
        }
    }

    /** 按学号删除学生 */
    public int deleteByNo(String studentNo) throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM student WHERE student_no=?")) {
            ps.setString(1, studentNo);
            return ps.executeUpdate();
        }
    }

    /** 学生总数 */
    public int count() throws SQLException {
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM student")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    /**
     * 各班级统计：人数、有成绩的课程门数、平均分、最高分、最低分。
     */
    public List<ClassStat> classStats() throws SQLException {
        String sql = "SELECT cl.name, COUNT(DISTINCT s.id), COUNT(DISTINCT sc.course_id), " +
                     "ROUND(AVG(sc.total),1), MAX(sc.total), MIN(sc.total) " +
                     "FROM class cl " +
                     "LEFT JOIN student s ON s.class_id = cl.id " +
                     "LEFT JOIN score sc ON sc.student_id = s.id " +
                     "AND sc.total IS NOT NULL AND sc.exam_type = '期末' " +
                     "GROUP BY cl.name ORDER BY cl.name";
        List<ClassStat> list = new ArrayList<>();
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                ClassStat cs = new ClassStat();
                cs.setName(rs.getString(1));
                cs.setStudents(rs.getInt(2));
                cs.setCourses(rs.getInt(3));
                cs.setAverage(rs.getDouble(4));
                cs.setMax(rs.getDouble(5));
                cs.setMin(rs.getDouble(6));
                list.add(cs);
            }
        }
        return list;
    }

    /** 重命名班级 */
    public int renameClass(int classId, String newName) throws SQLException {
        String sql = "UPDATE class SET name = ? WHERE id = ?";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, newName);
            ps.setInt(2, classId);
            return ps.executeUpdate();
        }
    }
}
