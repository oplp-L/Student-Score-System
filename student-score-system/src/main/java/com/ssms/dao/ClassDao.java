package com.ssms.dao;

import com.ssms.model.ClassInfo;
import com.ssms.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * 班级表（class）数据访问对象，v2.0 新增：班级实体化。
 */
public class ClassDao {

    private static final String BASE_SQL =
            "SELECT c.*, t.name AS head_name FROM class c " +
            "LEFT JOIN teacher t ON c.head_teacher = t.id ";

    private ClassInfo map(ResultSet rs) throws SQLException {
        ClassInfo c = new ClassInfo();
        c.setId(rs.getInt("id"));
        c.setName(rs.getString("name"));
        c.setGrade(rs.getString("grade"));
        c.setMajor(rs.getString("major"));
        int tid = rs.getInt("head_teacher");
        c.setHeadTeacherId(rs.wasNull() ? null : tid);
        c.setHeadTeacherName(rs.getString("head_name"));
        return c;
    }

    /** 全部班级（含班主任姓名） */
    public List<ClassInfo> findAll() throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(BASE_SQL + "ORDER BY c.name");
             ResultSet rs = ps.executeQuery()) {
            List<ClassInfo> list = new ArrayList<>();
            while (rs.next()) list.add(map(rs));
            return list;
        }
    }

    /** 按主键查询 */
    public ClassInfo findById(int id) throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(BASE_SQL + "WHERE c.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** 按名称查询（重命名查重用） */
    public ClassInfo findByName(String name) throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(BASE_SQL + "WHERE c.name = ?")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** 新增班级 */
    public int insert(ClassInfo c) throws SQLException {
        String sql = "INSERT INTO class(name,grade,major,head_teacher) VALUES(?,?,?,?)";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getName());
            ps.setString(2, c.getGrade());
            ps.setString(3, c.getMajor());
            if (c.getHeadTeacherId() == null) ps.setNull(4, java.sql.Types.INTEGER);
            else ps.setInt(4, c.getHeadTeacherId());
            return ps.executeUpdate();
        }
    }

    /** 修改班级 */
    public int update(ClassInfo c) throws SQLException {
        String sql = "UPDATE class SET name=?,grade=?,major=?,head_teacher=? WHERE id=?";
        try (Connection conn = DBUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getName());
            ps.setString(2, c.getGrade());
            ps.setString(3, c.getMajor());
            if (c.getHeadTeacherId() == null) ps.setNull(4, java.sql.Types.INTEGER);
            else ps.setInt(4, c.getHeadTeacherId());
            ps.setInt(5, c.getId());
            return ps.executeUpdate();
        }
    }

    /**
     * 删除班级：班内仍有学生时拒绝（返回 -1），否则删除。
     */
    public int deleteIfEmpty(int id) throws SQLException {
        try (Connection conn = DBUtil.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM student WHERE class_id = ?")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    if (rs.getInt(1) > 0) return -1;
                }
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM class WHERE id = ?")) {
                ps.setInt(1, id);
                return ps.executeUpdate();
            }
        }
    }

    /** 班级数 */
    public int count() throws SQLException {
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM class")) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
