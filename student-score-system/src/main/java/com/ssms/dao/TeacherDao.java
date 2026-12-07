package com.ssms.dao;

import com.ssms.model.Teacher;
import com.ssms.util.DBUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 教师表（teacher）数据访问对象。
 */
public class TeacherDao {

    private Teacher map(ResultSet rs) throws SQLException {
        Teacher t = new Teacher();
        t.setId(rs.getInt("id"));
        t.setTeacherNo(rs.getString("teacher_no"));
        t.setName(rs.getString("name"));
        t.setGender(rs.getString("gender"));
        t.setTitle(rs.getString("title"));
        t.setPhone(rs.getString("phone"));
        return t;
    }

    /** 按工号查询教师 */
    public Teacher findByNo(String teacherNo) throws SQLException {
        String sql = "SELECT * FROM teacher WHERE teacher_no = ?";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, teacherNo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** 教师列表（keyword 可按工号/姓名模糊过滤） */
    public List<Teacher> find(String keyword) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT * FROM teacher WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isEmpty()) {
            sql.append(" AND (teacher_no LIKE ? OR name LIKE ?)");
            String like = "%" + keyword + "%";
            args.add(like);
            args.add(like);
        }
        sql.append(" ORDER BY teacher_no");
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < args.size(); i++) ps.setObject(i + 1, args.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                List<Teacher> list = new ArrayList<>();
                while (rs.next()) list.add(map(rs));
                return list;
            }
        }
    }

    /** 新增教师 */
    public int insert(Teacher t) throws SQLException {
        String sql = "INSERT INTO teacher(teacher_no,name,gender,title,phone) VALUES(?,?,?,?,?)";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, t.getTeacherNo());
            ps.setString(2, t.getName());
            ps.setString(3, t.getGender());
            ps.setString(4, t.getTitle());
            ps.setString(5, t.getPhone());
            return ps.executeUpdate();
        }
    }

    /** 修改教师信息 */
    public int update(Teacher t) throws SQLException {
        String sql = "UPDATE teacher SET name=?,gender=?,title=?,phone=? WHERE teacher_no=?";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, t.getName());
            ps.setString(2, t.getGender());
            ps.setString(3, t.getTitle());
            ps.setString(4, t.getPhone());
            ps.setString(5, t.getTeacherNo());
            return ps.executeUpdate();
        }
    }

    /** 按工号删除教师 */
    public int deleteByNo(String teacherNo) throws SQLException {
        String sql = "DELETE FROM teacher WHERE teacher_no=?";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, teacherNo);
            return ps.executeUpdate();
        }
    }

    /** 教师总数 */
    public int count() throws SQLException {
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM teacher")) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
