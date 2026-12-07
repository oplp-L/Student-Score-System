package com.ssms.dao;

import com.ssms.model.Course;
import com.ssms.model.Score;
import com.ssms.model.Student;
import com.ssms.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 成绩表（score）数据访问对象 v2.0：
 * 平时 / 期末 / 总评三列成绩、考试类型（期末 / 补考 / 重修）、
 * 班级排名（并列同名次）、学业预警统计。
 */
public class ScoreDao {

    /** 联查学生与课程的公共 SQL（班级名称来自 class 表联查） */
    private static final String JOIN_SQL =
            "SELECT sc.id, sc.student_id, sc.course_id, sc.term, sc.exam_type, " +
            "       sc.regular, sc.`final`, sc.total, sc.updated_at, " +
            "       s.student_no, s.name AS student_name, cl.name AS class_name, " +
            "       co.course_no, co.name AS course_name, co.credit, co.regular_ratio, " +
            "       t.name AS teacher_name " +
            "FROM score sc " +
            "JOIN student s ON sc.student_id = s.id " +
            "JOIN class cl ON s.class_id = cl.id " +
            "JOIN course co ON sc.course_id = co.id " +
            "LEFT JOIN teacher t ON co.teacher_id = t.id ";

    private Score map(ResultSet rs) throws SQLException {
        Score sc = new Score();
        sc.setId(rs.getInt("id"));
        sc.setStudentId(rs.getInt("student_id"));
        sc.setCourseId(rs.getInt("course_id"));
        sc.setTerm(rs.getString("term"));
        sc.setExamType(rs.getString("exam_type"));
        sc.setRegular(rs.getBigDecimal("regular"));
        sc.setFinalScore(rs.getBigDecimal("final"));
        sc.setTotal(rs.getBigDecimal("total"));
        sc.setStudentNo(rs.getString("student_no"));
        sc.setStudentName(rs.getString("student_name"));
        sc.setClassName(rs.getString("class_name"));
        sc.setCourseNo(rs.getString("course_no"));
        sc.setCourseName(rs.getString("course_name"));
        sc.setCredit(rs.getBigDecimal("credit"));
        sc.setTeacherName(rs.getString("teacher_name"));
        return sc;
    }

    /**
     * 录入 / 覆盖一条成绩：同一（学生、课程、学期、考试类型）只保留一条。
     */
    public int upsert(int studentId, int courseId, String term, String examType,
                      java.math.BigDecimal regular, java.math.BigDecimal finalScore,
                      java.math.BigDecimal total) throws SQLException {
        String sql = "INSERT INTO score(student_id,course_id,term,exam_type,regular,`final`,total) " +
                     "VALUES(?,?,?,?,?,?,?) " +
                     "ON DUPLICATE KEY UPDATE regular=VALUES(regular), `final`=VALUES(`final`), " +
                     "total=VALUES(total)";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            ps.setInt(2, courseId);
            ps.setString(3, term);
            ps.setString(4, examType);
            ps.setBigDecimal(5, regular);
            ps.setBigDecimal(6, finalScore);
            ps.setBigDecimal(7, total);
            return ps.executeUpdate();
        }
    }

    /** 按主键删除成绩 */
    public int deleteById(int id) throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM score WHERE id=?")) {
            ps.setInt(1, id);
            return ps.executeUpdate();
        }
    }

    /** 按主键查询一条成绩 */
    public Score findById(int id) throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(JOIN_SQL + "WHERE sc.id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /**
     * 查找某学生某课程某学期的期末成绩行（补考 / 重修行不在此列）。
     */
    public Score findFinalRow(int studentId, int courseId, String term) throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     JOIN_SQL + "WHERE sc.student_id=? AND sc.course_id=? AND sc.term=? " +
                     "AND sc.exam_type='期末'")) {
            ps.setInt(1, studentId);
            ps.setInt(2, courseId);
            ps.setString(3, term);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    /**
     * 批量录入某课程某学期某考试类型的成绩：同一事务提交，任一条失败整体回滚。
     */
    public int batchUpsert(int courseId, String term, String examType,
                           List<Integer> studentIds,
                           List<java.math.BigDecimal> regulars,
                           List<java.math.BigDecimal> finals,
                           List<java.math.BigDecimal> totals) throws SQLException {
        String sql = "INSERT INTO score(student_id,course_id,term,exam_type,regular,`final`,total) " +
                     "VALUES(?,?,?,?,?,?,?) " +
                     "ON DUPLICATE KEY UPDATE regular=VALUES(regular), `final`=VALUES(`final`), " +
                     "total=VALUES(total)";
        Connection c = null;
        try {
            c = DBUtil.getConnection();
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (int i = 0; i < studentIds.size(); i++) {
                    ps.setInt(1, studentIds.get(i));
                    ps.setInt(2, courseId);
                    ps.setString(3, term);
                    ps.setString(4, examType);
                    ps.setBigDecimal(5, regulars.get(i));
                    ps.setBigDecimal(6, finals.get(i));
                    ps.setBigDecimal(7, totals.get(i));
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            c.commit();
            return studentIds.size();
        } catch (SQLException e) {
            if (c != null) c.rollback();
            throw e;
        } finally {
            if (c != null) { c.setAutoCommit(true); c.close(); }
        }
    }

    /**
     * 多条件查询：studentId / term / courseId / className / examType 均可为 null。
     */
    public List<Score> find(Integer studentId, String term, Integer courseId,
                            String className, String examType) throws SQLException {
        StringBuilder sql = new StringBuilder(JOIN_SQL + "WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (studentId != null) { sql.append(" AND sc.student_id = ?"); args.add(studentId); }
        if (term != null && !term.isEmpty()) { sql.append(" AND sc.term = ?"); args.add(term); }
        if (courseId != null) { sql.append(" AND sc.course_id = ?"); args.add(courseId); }
        if (className != null && !className.isEmpty()) { sql.append(" AND cl.name = ?"); args.add(className); }
        if (examType != null && !examType.isEmpty()) { sql.append(" AND sc.exam_type = ?"); args.add(examType); }
        sql.append(" ORDER BY sc.term DESC, s.student_no, co.course_no");
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < args.size(); i++) ps.setObject(i + 1, args.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                List<Score> list = new ArrayList<>();
                while (rs.next()) list.add(map(rs));
                return list;
            }
        }
    }

    /** 某课程某学期（期末类型）的成绩列表 */
    public List<Score> findFinalByCourse(int courseId, String term) throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     JOIN_SQL + "WHERE sc.course_id = ? AND sc.term = ? " +
                     "AND sc.exam_type = '期末' ORDER BY s.student_no")) {
            ps.setInt(1, courseId);
            ps.setString(2, term);
            try (ResultSet rs = ps.executeQuery()) {
                List<Score> list = new ArrayList<>();
                while (rs.next()) list.add(map(rs));
                return list;
            }
        }
    }

    /** 某课程某学期（期末类型）按班级过滤的成绩列表 */
    public List<Score> findByCourseAndClass(int courseId, String term,
                                            String className) throws SQLException {
        StringBuilder sql = new StringBuilder(
                JOIN_SQL + "WHERE sc.course_id = ? AND sc.term = ? AND sc.exam_type = '期末'");
        List<Object> args = new ArrayList<>();
        args.add(courseId);
        args.add(term);
        if (className != null && !className.isEmpty()) {
            sql.append(" AND cl.name = ?");
            args.add(className);
        }
        sql.append(" ORDER BY s.student_no");
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < args.size(); i++) ps.setObject(i + 1, args.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                List<Score> list = new ArrayList<>();
                while (rs.next()) list.add(map(rs));
                return list;
            }
        }
    }

    /** 补考 / 重修记录列表 */
    public List<Score> findMakeup(int courseId, String term) throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     JOIN_SQL + "WHERE sc.course_id = ? AND sc.term = ? " +
                     "AND sc.exam_type <> '期末' ORDER BY s.student_no")) {
            ps.setInt(1, courseId);
            ps.setString(2, term);
            try (ResultSet rs = ps.executeQuery()) {
                List<Score> list = new ArrayList<>();
                while (rs.next()) list.add(map(rs));
                return list;
            }
        }
    }

    /** 学生的不及格记录（期末类型，总评 < 60） */
    public List<Score> findFailedFinal(int studentId) throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     JOIN_SQL + "WHERE sc.student_id = ? AND sc.exam_type = '期末' " +
                     "AND sc.total IS NOT NULL AND sc.total < 60 ORDER BY sc.term")) {
            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Score> list = new ArrayList<>();
                while (rs.next()) list.add(map(rs));
                return list;
            }
        }
    }

    /**
     * 学业预警统计（全校）：期末总评 < 60 且该课程学期没有通过的补考记录。
     * 返回每名学生一条：[student_no, name, class_name, 挂科门数, 挂科课程明细, 等级占位]。
     */
    public List<Object[]> warningStats() throws SQLException {
        String sql =
            "SELECT s.student_no, s.name, cl.name, COUNT(*) AS failed, " +
            "       GROUP_CONCAT(CONCAT(sc.term, ' ', co.name) SEPARATOR '；') AS detail " +
            "FROM score sc " +
            "JOIN student s ON sc.student_id = s.id " +
            "JOIN class cl ON s.class_id = cl.id " +
            "JOIN course co ON sc.course_id = co.id " +
            "WHERE sc.exam_type = '期末' AND sc.total IS NOT NULL AND sc.total < 60 " +
            "AND NOT EXISTS (" +
            "    SELECT 1 FROM score mk WHERE mk.student_id = sc.student_id " +
            "    AND mk.course_id = sc.course_id AND mk.term = sc.term " +
            "    AND mk.exam_type = '补考' AND mk.total >= 60) " +
            "GROUP BY s.id, s.student_no, s.name, cl.name " +
            "ORDER BY failed DESC, s.student_no";
        List<Object[]> list = new ArrayList<>();
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new Object[]{ rs.getString(1), rs.getString(2),
                        rs.getString(3), rs.getInt(4), rs.getString(5), null });
            }
        }
        return list;
    }

    /** 学生各学期平均分（趋势图，按总评） */
    public Map<String, Double> termAverages(int studentId) throws SQLException {
        String sql = "SELECT term, ROUND(AVG(total),1) FROM score " +
                     "WHERE student_id=? AND exam_type='期末' AND total IS NOT NULL " +
                     "GROUP BY term ORDER BY term";
        Map<String, Double> m = new LinkedHashMap<>();
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) m.put(rs.getString(1), rs.getDouble(2));
            }
        }
        return m;
    }

    /** 学生有过成绩记录的学期（降序） */
    public Set<String> termsOfStudent(Integer studentId) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT DISTINCT term FROM score WHERE exam_type='期末'");
        if (studentId != null) sql.append(" AND student_id = ?");
        sql.append(" ORDER BY term DESC");
        Set<String> set = new LinkedHashSet<>();
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            if (studentId != null) ps.setInt(1, studentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) set.add(rs.getString(1));
            }
        }
        return set;
    }

    /**
     * 班级排名（并列同名次，竞赛排名法）：同一班级、同学期、期末类型，
     * 按平均总评从高到低；平均分相同名次相同，下一名次跳过。
     * @return 每项为 [学号, 姓名, 平均分]，并已按名次排序
     */
    public List<Object[]> classRanking(String className, String term) throws SQLException {
        String sql = "SELECT s.student_no, s.name, ROUND(AVG(sc.total),1) AS avg_score " +
                     "FROM score sc JOIN student s ON sc.student_id = s.id " +
                     "JOIN class cl ON s.class_id = cl.id " +
                     "WHERE cl.name = ? AND sc.exam_type='期末' AND sc.total IS NOT NULL " +
                     "AND (? IS NULL OR sc.term = ?) " +
                     "GROUP BY s.id, s.student_no, s.name ORDER BY avg_score DESC";
        List<Object[]> list = new ArrayList<>();
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, className);
            ps.setString(2, term);
            ps.setString(3, term);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Object[]{ rs.getString(1), rs.getString(2), rs.getDouble(3) });
                }
            }
        }
        // 竞赛排名法：并列同名次
        double prev = Double.NaN;
        int rank = 0;
        for (int i = 0; i < list.size(); i++) {
            double avg = (Double) list.get(i)[2];
            rank = (avg == prev) ? rank : i + 1;
            prev = avg;
            list.set(i, new Object[]{ list.get(i)[0], list.get(i)[1], list.get(i)[2], rank });
        }
        return list;
    }

    /**
     * 单科班级排名：某学生某课程某学期（期末）在班级内的名次与班级人数。
     * @return [名次, 班级内人数]；该生无此课程成绩时返回 null
     */
    public int[] courseRank(int studentId, int courseId, String term) throws SQLException {
        StudentDao sd = new StudentDao();
        Student me = sd.findById(studentId);
        if (me == null) return null;
        String sql = "SELECT s.id AS student_id, ROUND(sc.total,1) AS total " +
                     "FROM score sc JOIN student s ON sc.student_id = s.id " +
                     "WHERE s.class_id = ? AND sc.course_id = ? AND sc.term = ? " +
                     "AND sc.exam_type = '期末' AND sc.total IS NOT NULL " +
                     "ORDER BY sc.total DESC";
        List<double[]> rows = new ArrayList<>();
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, me.getClassId());
            ps.setInt(2, courseId);
            ps.setString(3, term);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(new double[]{ rs.getInt(1), rs.getDouble(2) });
            }
        }
        if (rows.isEmpty()) return null;
        // 竞赛排名法
        int rank = 0, count = 0;
        double prev = Double.NaN;
        for (int i = 0; i < rows.size(); i++) {
            count++;
            double total = rows.get(i)[1];
            rank = (total == prev) ? rank : i + 1;
            prev = total;
            if ((int) rows.get(i)[0] == studentId) {
                return new int[]{ rank, rows.size() };
            }
        }
        return null;
    }

    /**
     * 课程维度统计：人数 / 平均分 / 最高分 / 最低分 / 及格人数（按总评）。
     * @return [人数, 平均, 最高, 最低, 及格数]，无数据返回 null
     */
    public double[] courseStats(int courseId, String term, String className) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*), ROUND(AVG(sc.total),1), MAX(sc.total), MIN(sc.total), " +
                "SUM(CASE WHEN sc.total >= 60 THEN 1 ELSE 0 END) " +
                "FROM score sc JOIN student s ON sc.student_id = s.id " +
                "JOIN class cl ON s.class_id = cl.id " +
                "WHERE sc.course_id = ? AND sc.term = ? AND sc.exam_type = '期末' " +
                "AND sc.total IS NOT NULL");
        List<Object> args = new ArrayList<>();
        args.add(courseId);
        args.add(term);
        if (className != null && !className.isEmpty()) {
            sql.append(" AND cl.name = ?");
            args.add(className);
        }
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < args.size(); i++) ps.setObject(i + 1, args.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    return new double[]{ rs.getInt(1), rs.getDouble(2),
                            rs.getDouble(3), rs.getDouble(4), rs.getInt(5) };
                }
                return null;
            }
        }
    }

    /** 某课程某学期各班平均分（按总评） */
    public Map<String, Double> classComparison(int courseId, String term) throws SQLException {
        String sql = "SELECT cl.name, ROUND(AVG(sc.total),1) " +
                     "FROM score sc JOIN student s ON sc.student_id = s.id " +
                     "JOIN class cl ON s.class_id = cl.id " +
                     "WHERE sc.course_id = ? AND sc.term = ? AND sc.exam_type = '期末' " +
                     "AND sc.total IS NOT NULL GROUP BY cl.name ORDER BY cl.name";
        Map<String, Double> m = new LinkedHashMap<>();
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, courseId);
            ps.setString(2, term);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) m.put(rs.getString(1), rs.getDouble(2));
            }
        }
        return m;
    }

    /** 各班级总平均分（管理员总览） */
    public Map<String, Double> classAverages() throws SQLException {
        String sql = "SELECT cl.name, ROUND(AVG(sc.total),1) FROM score sc " +
                     "JOIN student s ON sc.student_id = s.id " +
                     "JOIN class cl ON s.class_id = cl.id " +
                     "WHERE sc.exam_type='期末' AND sc.total IS NOT NULL " +
                     "GROUP BY cl.name ORDER BY cl.name";
        Map<String, Double> m = new LinkedHashMap<>();
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) m.put(rs.getString(1), rs.getDouble(2));
        }
        return m;
    }

    /** 成绩记录总数 */
    public int count() throws SQLException {
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM score")) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
