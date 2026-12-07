package com.ssms.dao;

import com.ssms.model.User;
import com.ssms.util.DBUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户账号表（user）数据访问对象。
 */
public class UserDao {

    /** 将结果集当前行映射为 User 对象 */
    private User map(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getInt("id"));
        u.setUsername(rs.getString("username"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setRole(rs.getString("role"));
        u.setRefNo(rs.getString("ref_no"));
        u.setStatus(rs.getInt("status"));
        java.sql.Timestamp t = rs.getTimestamp("created_at");
        u.setCreatedAt(t == null ? "" : new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(t));
        return u;
    }

    /** 按登录名查询账号，不存在返回 null */
    public User findByUsername(String username) throws SQLException {
        String sql = "SELECT * FROM `user` WHERE username = ?";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /** 查询全部账号（管理员账号管理页面） */
    public List<User> findAll() throws SQLException {
        String sql = "SELECT * FROM `user` ORDER BY role, username";
        List<User> list = new ArrayList<>();
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(map(rs));
        }
        return list;
    }

    /**
     * 新增账号（管理员为新建学生/教师自动开号时调用）
     * @param passwordHash 已加密的密码摘要
     */
    public int insert(String username, String passwordHash, String role, String refNo) throws SQLException {
        String sql = "INSERT INTO `user`(username,password_hash,role,ref_no,status) VALUES(?,?,?,?,1)";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, passwordHash);
            ps.setString(3, role);
            ps.setString(4, refNo);
            return ps.executeUpdate();
        }
    }

    /** 修改密码摘要 */
    public int updatePassword(String username, String newPasswordHash) throws SQLException {
        String sql = "UPDATE `user` SET password_hash=? WHERE username=?";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, newPasswordHash);
            ps.setString(2, username);
            return ps.executeUpdate();
        }
    }

    /** 启用/停用账号 */
    public int updateStatus(String username, int status) throws SQLException {
        String sql = "UPDATE `user` SET status=? WHERE username=?";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, status);
            ps.setString(2, username);
            return ps.executeUpdate();
        }
    }

    /** 删除账号（停用更安全，此处供管理员彻底删除） */
    public int deleteByUsername(String username) throws SQLException {
        String sql = "DELETE FROM `user` WHERE username=?";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            return ps.executeUpdate();
        }
    }

    /**
     * 按角色统计账号数量（管理员数据总览的饼图数据源）
     * @return 角色中文名 -> 数量
     */
    public Map<String, Integer> countByRole() throws SQLException {
        String sql = "SELECT role, COUNT(*) FROM `user` GROUP BY role";
        Map<String, Integer> m = new LinkedHashMap<>();
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                String role = rs.getString(1);
                String name = User.ROLE_ADMIN.equals(role) ? "管理员"
                            : User.ROLE_TEACHER.equals(role) ? "教师"
                            : User.ROLE_STUDENT.equals(role) ? "学生" : role;
                m.put(name, rs.getInt(2));
            }
        }
        return m;
    }

    /** 统计账号总数 */
    public int count() throws SQLException {
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM `user`")) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
