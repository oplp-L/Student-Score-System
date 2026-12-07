package com.ssms.service;

import com.ssms.dao.CourseDao;
import com.ssms.dao.ScoreDao;
import com.ssms.dao.ScDao;
import com.ssms.dao.StudentDao;
import com.ssms.model.Course;
import com.ssms.model.Score;
import com.ssms.model.Sc;
import com.ssms.model.Student;
import com.ssms.util.GPACalUtil;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 学生端业务 v2.0：成绩查询（含单科班级排名）、绩点、班级排名（并列同名次）、
 * 学期趋势、学业预警、个人成绩单、我的选课。
 */
public class StudentService {

    private final ScoreDao scoreDao = new ScoreDao();
    private final StudentDao studentDao = new StudentDao();
    private final CourseDao courseDao = new CourseDao();
    private final ScDao scDao = new ScDao();

    /** 成绩概览：平均分、GPA、已修学分、班级名次 / 总人数 */
    public static class Summary {
        public double average;
        public double gpa;
        public double credits;
        public int rank;
        public int total;
    }

    /** 学业预警等级 */
    public static class Warning {
        public int failedCount;   // 尚未通过的课程门数
        public String level;      // 红色预警 / 学业提示
        public List<Score> failed; // 不及格课程明细
    }

    /** 按学号取出学生档案 */
    public Student findMe(String studentNo) throws SQLException {
        return studentDao.findByNo(studentNo);
    }

    /** 按条件查询本人成绩（term / courseId / examType 可为 null） */
    public List<Score> myScores(int studentId, String term, Integer courseId,
                                String examType) throws SQLException {
        List<Score> list = scoreDao.find(studentId, term, courseId, null, examType);
        // 逐行补算单科班级排名（期末类型）
        for (Score sc : list) {
            if ("期末".equals(sc.getExamType()) && sc.getTotal() != null) {
                int[] rk = scoreDao.courseRank(studentId, sc.getCourseId(), sc.getTerm());
                if (rk != null) sc.setClassRank(rk[0]);
            }
        }
        return list;
    }

    /** 本人不及格（期末）课程，排除已通过补考的课程 */
    public List<Score> myFailedCourses(int studentId) throws SQLException {
        List<Score> failed = scoreDao.findFailedFinal(studentId);
        failed.removeIf(this::clearedByMakeup);
        return failed;
    }

    /** 某条期末不及格记录是否已被通过的补考覆盖 */
    private boolean clearedByMakeup(Score failed) {
        try {
            for (Score mk : scoreDao.findMakeup(failed.getCourseId(), failed.getTerm())) {
                if (failed.getStudentId() == mk.getStudentId()
                        && mk.getTotal() != null && mk.getTotal().doubleValue() >= 60) {
                    return true;
                }
            }
        } catch (SQLException ignore) {
            // 查询失败按未覆盖处理
        }
        return false;
    }

    /** 学业预警：挂科（补考通过后不计）≥2 门 → 红色预警，1 门 → 学业提示 */
    public Warning myWarning(int studentId) throws SQLException {
        List<Score> failed = myFailedCourses(studentId);
        Warning w = new Warning();
        w.failedCount = failed.size();
        w.failed = failed;
        w.level = failed.size() >= 2 ? "红色预警" :
                  failed.size() == 1 ? "学业提示" : "无";
        return w;
    }

    /** 本人选课记录 */
    public List<Sc> mySelections(int studentId) throws SQLException {
        return scDao.findByStudent(studentId);
    }

    /** 本学期可选（未选）课程 */
    public List<Course> selectableCourses(int studentId, String term) throws SQLException {
        return scDao.findSelectable(studentId, term);
    }

    /** 本人有过成绩的学期（降序） */
    public Set<String> myTerms(int studentId) throws SQLException {
        return scoreDao.termsOfStudent(studentId);
    }

    /** 本人有过成绩的课程 */
    public List<Course> myCourses(int studentId) throws SQLException {
        return courseDao.findCoursesOfStudent(studentId);
    }

    /** 各学期平均分趋势 */
    public Map<String, Double> myTermTrend(int studentId) throws SQLException {
        return scoreDao.termAverages(studentId);
    }

    /**
     * 成绩概览：平均分、GPA、已修学分、班级排名（并列同名次）。
     */
    public Summary summary(int studentId, String term) throws SQLException {
        List<Score> scores = scoreDao.find(studentId, term, null, null, "期末");
        List<Double> values = new ArrayList<>();
        List<Double> points = new ArrayList<>();
        List<Double> credits = new ArrayList<>();
        for (Score sc : scores) {
            if (sc.getTotal() == null || sc.getCredit() == null) continue;
            values.add(sc.getTotal().doubleValue());
            points.add(GPACalUtil.toGradePoint(sc.getTotal().doubleValue()));
            credits.add(sc.getCredit().doubleValue());
        }
        Summary s = new Summary();
        s.average = GPACalUtil.average(toArr(values));
        s.gpa = GPACalUtil.weightedGPA(toArr(points), toArr(credits));
        double creditSum = 0;
        for (Double c : credits) creditSum += c;
        s.credits = creditSum;

        Student me = studentDao.findById(studentId);
        if (me != null) {
            List<Object[]> ranking = scoreDao.classRanking(me.getClassName(), term);
            s.total = ranking.size();
            for (Object[] row : ranking) {
                if (row[0].toString().equals(me.getStudentNo())) {
                    s.rank = (Integer) row[3];
                    break;
                }
            }
        }
        return s;
    }

    /** 某学期各科成绩：课程名 -> 总评（柱状图 / 雷达图数据源） */
    public Map<String, Double> courseScoresOfTerm(int studentId, String term) throws SQLException {
        Map<String, Double> m = new LinkedHashMap<>();
        for (Score sc : scoreDao.find(studentId, term, null, null, "期末")) {
            if (sc.getTotal() != null) m.put(sc.getCourseName(), sc.getTotal().doubleValue());
        }
        return m;
    }

    /** 个人成绩单：按学期分组（学期 -> 成绩列表），供成绩单页渲染 */
    public Map<String, List<Score>> transcript(int studentId) throws SQLException {
        Map<String, List<Score>> m = new LinkedHashMap<>();
        for (Score sc : scoreDao.find(studentId, null, null, null, "期末")) {
            m.computeIfAbsent(sc.getTerm(), k -> new ArrayList<>()).add(sc);
        }
        return m;
    }

    private double[] toArr(List<Double> list) {
        double[] arr = new double[list.size()];
        for (int i = 0; i < list.size(); i++) arr[i] = list.get(i);
        return arr;
    }
}
