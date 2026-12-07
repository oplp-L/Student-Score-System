package com.ssms.dao;

import com.ssms.model.ScoreLog;
import com.ssms.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * 成绩变更审计表（score_log）数据访问对象，v2.0 新增。
 * 教师 / 管理员对成绩的每一次录入、修改、删除都写一条记录，可追溯。
 */
public class ScoreLogDao {

    /* 审计表自带学生 / 课程快照，无需 JOIN（成绩删除后记录仍完整可读） */

    private ScoreLog map(ResultSet rs) throws SQLException {
        ScoreLog lg = new ScoreLog();
        lg.setId(rs.getInt("id"));
        lg.setScoreId(rs.getInt("score_id"));
        lg.setOperator(rs.getString("operator"));
        lg.setAction(rs.getString("action"));
        lg.setOldValue(rs.getString("old_value"));
        lg.setNewValue(rs.getString("new_value"));
        java.sql.Timestamp t = rs.getTimestamp("change_time");
        lg.setChangeTime(t == null ? "" :
                new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(t));
        lg.setStudentNo(rs.getString("student_no"));
        lg.setStudentName(rs.getString("student_name"));
        lg.setCourseName(rs.getString("course_name"));
        lg.setTerm(rs.getString("term"));
        return lg;
    }

    /**
     * 写一条审计记录（携带学生 / 课程快照，成绩删除后记录仍完整可读）。
     */
    public int write(int scoreId, String operator, String action, String studentNo,
                     String studentName, String courseName, String term,
                     String oldValue, String newValue) throws SQLException {
        String sql = "INSERT INTO score_log(score_id,operator,action,student_no,student_name," +
                     "course_name,term,old_value,new_value) VALUES(?,?,?,?,?,?,?,?,?)";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, scoreId);
            ps.setString(2, operator);
            ps.setString(3, action);
            ps.setString(4, studentNo);
            ps.setString(5, studentName);
            ps.setString(6, courseName);
            ps.setString(7, term);
            ps.setString(8, oldValue);
            ps.setString(9, newValue);
            return ps.executeUpdate();
        }
    }

    /**
     * 审计查询：按操作人过滤（可空），最多返回最近 limit 条。
     */
    public List<ScoreLog> findRecent(String operator, int limit) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT * FROM score_log WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (operator != null && !operator.isEmpty()) {
            sql.append(" AND operator = ?");
            args.add(operator);
        }
        sql.append(" ORDER BY id DESC LIMIT ?");
        args.add(limit);
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < args.size(); i++) ps.setObject(i + 1, args.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                List<ScoreLog> list = new ArrayList<>();
                while (rs.next()) list.add(map(rs));
                return list;
            }
        }
    }

    /** 审计记录总数 */
    public int count() throws SQLException {
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM score_log")) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
