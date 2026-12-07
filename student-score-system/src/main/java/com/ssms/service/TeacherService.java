package com.ssms.service;

import com.ssms.dao.ClassDao;
import com.ssms.dao.CourseDao;
import com.ssms.dao.ScoreDao;
import com.ssms.dao.ScoreLogDao;
import com.ssms.dao.ScDao;
import com.ssms.dao.StudentDao;
import com.ssms.model.Course;
import com.ssms.model.Score;
import com.ssms.model.ScoreLog;
import com.ssms.model.Sc;
import com.ssms.model.Student;
import com.ssms.dao.TeacherDao;
import com.ssms.model.Teacher;
import com.ssms.util.LogUtil;
import com.ssms.util.ScoreRule;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 教师端业务 v2.0：
 * 平时 / 期末双成绩录入（总评按课程权重自动计算）、选课名单与添加选课、
 * 成绩修改留痕审计、班级统计与对比、Excel 导入导出。
 */
public class TeacherService {

    private final ScoreDao scoreDao = new ScoreDao();
    private final CourseDao courseDao = new CourseDao();
    private final StudentDao studentDao = new StudentDao();
    private final ScDao scDao = new ScDao();
    private final ScoreLogDao logDao = new ScoreLogDao();
    private final TeacherDao teacherDao = new TeacherDao();
    private final ExcelUtil excelUtil = new ExcelUtil();

    /** 按工号取出教师档案 */
    public Teacher findMe(String teacherNo) throws SQLException {
        return teacherDao.findByNo(teacherNo);
    }

    /** 我的课程列表 */
    public List<Course> myCourses(int teacherId) throws SQLException {
        return courseDao.findByTeacherId(teacherId);
    }

    /** 全部课程列表 */
    public List<Course> allCourses() throws SQLException {
        return courseDao.findAll();
    }

    /** 全部学期 */
    public Set<String> allTerms() throws SQLException {
        return courseDao.allTerms();
    }

    /** 全部班级 */
    public Set<String> allClasses() throws SQLException {
        Set<String> names = new LinkedHashSet<>();
        for (com.ssms.model.ClassInfo c : new ClassDao().findAll()) {
            names.add(c.getName());
        }
        return names;
    }

    /** 学生列表（按班级名过滤） */
    public List<Student> students(String className) throws SQLException {
        return studentDao.find(null, null, null).stream()
                .filter(s -> className == null || className.equals(s.getClassName()))
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * 某课程某学期的录入名单 = 选课名单。
     * 返回选课记录（含已录入的期末成绩，可空）。
     */
    public List<Sc> entryList(int courseId, String term) throws SQLException {
        return scDao.findByCourse(courseId, term);
    }

    /** 把若干学生加入课程选课（跳过已选），返回实际添加人数 */
    public int addStudentsToCourse(List<Integer> studentIds, int courseId, String term)
            throws SQLException {
        int added = 0;
        for (Integer sid : studentIds) {
            if (!scDao.exists(sid, courseId, term)) {
                scDao.insert(sid, courseId, term);
                added++;
            }
        }
        return added;
    }

    /** 多条件查询成绩（教师端查询页） */
    public List<Score> queryScores(String term, Integer courseId, String className)
            throws SQLException {
        return scoreDao.find(null, term, courseId, className, null);
    }

    /** 某课程某学期期末成绩列表 */
    public List<Score> courseScores(int courseId, String term) throws SQLException {
        return scoreDao.findFinalByCourse(courseId, term);
    }

    /** 某课程某学期补考 / 重修记录 */
    public List<Score> makeupScores(int courseId, String term) throws SQLException {
        return scoreDao.findMakeup(courseId, term);
    }

    /** 按课程权重计算总评（保留 1 位小数） */
    public static BigDecimal calcTotal(BigDecimal regular, BigDecimal finalScore,
                                       BigDecimal ratio) {
        double r = ratio == null ? 0.30 : ratio.doubleValue();
        double v = regular.doubleValue() * r + finalScore.doubleValue() * (1 - r);
        return BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP);
    }

    /**
     * 批量保存成绩（平时 / 期末两列，总评自动计算）：
     * ① 逐行校验两个成绩均为 0-100 的数值；
     * ② 同一事务批量写库；
     * ③ 与库中原值比对，发生变化的行写入成绩变更审计表（留痕）。
     *
     * @param entries 学号 -> [平时文本, 期末文本]（空白 = 未录入，跳过）
     * @return 校验失败明细；为空表示保存成功
     */
    public List<String> saveScores(int courseId, String term,
                                   LinkedHashMap<String, String[]> entries,
                                   String operator) throws SQLException {
        List<String> errors = new ArrayList<>();
        Course course = courseDao.findById(courseId);
        List<Integer> ids = new ArrayList<>();
        List<BigDecimal> regulars = new ArrayList<>();
        List<BigDecimal> finals = new ArrayList<>();
        List<BigDecimal> totals = new ArrayList<>();
        Map<String, Score> before = new LinkedHashMap<>();

        for (Map.Entry<String, String[]> e : entries.entrySet()) {
            String no = e.getKey();
            String[] pair = e.getValue();
            if (ScoreRule.isBlank(pair[0]) && ScoreRule.isBlank(pair[1])) continue;
            Student st = studentDao.findByNo(no);
            if (st == null) {
                errors.add("学号 " + no + " 不存在");
                continue;
            }
            try {
                BigDecimal reg = ScoreRule.parse(pair[0]);
                BigDecimal fin = ScoreRule.parse(pair[1]);
                BigDecimal total = calcTotal(reg, fin, course.getRegularRatio());
                ids.add(st.getId());
                regulars.add(reg);
                finals.add(fin);
                totals.add(total);
                Score old = scoreDao.findFinalRow(st.getId(), courseId, term);
                before.put(no, old);
            } catch (IllegalArgumentException ex) {
                errors.add("学号 " + no + "：" + ex.getMessage());
            }
        }
        if (!errors.isEmpty() || ids.isEmpty()) {
            return errors;
        }
        scoreDao.batchUpsert(courseId, term, "期末", ids, regulars, finals, totals);

        /* 审计留痕：与保存前比对，逐行写入（含学生 / 课程快照） */
        for (int i = 0; i < ids.size(); i++) {
            Integer sid = ids.get(i);
            Student st = studentDao.findById(sid);
            Score old = before.get(st == null ? "" : st.getStudentNo());
            boolean isNew = old == null;
            boolean changed = isNew
                    || notEquals(old.getRegular(), regulars.get(i))
                    || notEquals(old.getFinalScore(), finals.get(i))
                    || notEquals(old.getTotal(), totals.get(i));
            if (!isNew && !changed) continue;
            Score cur = scoreDao.findById(scoreIdOf(sid, courseId, term));
            String oldText = isNew ? "（无）" : fmt(old.getRegular(), old.getFinalScore(), old.getTotal());
            String newText = fmt(regulars.get(i), finals.get(i), totals.get(i));
            logDao.write(cur == null ? 0 : cur.getId(), operator,
                    isNew ? "录入" : "修改", st == null ? "" : st.getStudentNo(),
                    st == null ? "" : st.getName(), course.getName(), term,
                    oldText, newText);
        }
        LogUtil.log(operator, "批量录入成绩",
                "课程 " + courseId + " 学期 " + term + " 共 " + ids.size() + " 条");
        return errors;
    }

    private int scoreIdOf(int studentId, int courseId, String term) throws SQLException {
        Score row = scoreDao.findFinalRow(studentId, courseId, term);
        return row == null ? 0 : row.getId();
    }

    private boolean notEquals(BigDecimal a, BigDecimal b) {
        if (a == null && b == null) return false;
        if (a == null || b == null) return true;
        return a.compareTo(b) != 0;
    }

    private String fmt(BigDecimal reg, BigDecimal fin, BigDecimal total) {
        return "平时 " + (reg == null ? "-" : reg.toPlainString())
                + "，期末 " + (fin == null ? "-" : fin.toPlainString())
                + "，总评 " + (total == null ? "-" : total.toPlainString());
    }

    /** 修改一条成绩（写审计留痕）；返回 null 表示成功 */
    public String updateScore(int scoreId, String regularText, String finalText,
                              String operator) throws SQLException {
        BigDecimal reg, fin;
        try {
            reg = ScoreRule.parse(regularText);
            fin = ScoreRule.parse(finalText);
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
        Score row = scoreDao.findById(scoreId);
        if (row == null) return "成绩记录不存在";
        Course course = courseDao.findById(row.getCourseId());
        BigDecimal total = calcTotal(reg, fin, course.getRegularRatio());
        scoreDao.upsert(row.getStudentId(), row.getCourseId(), row.getTerm(),
                row.getExamType(), reg, fin, total);
        logDao.write(scoreId, operator, "修改", row.getStudentNo(), row.getStudentName(),
                row.getCourseName(), row.getTerm(),
                fmt(row.getRegular(), row.getFinalScore(), row.getTotal()),
                fmt(reg, fin, total));
        LogUtil.log(operator, "修改成绩", "成绩 id=" + scoreId + " 总评改为 " + total);
        return null;
    }

    /** 删除一条成绩（写审计留痕） */
    public void deleteScore(int scoreId, String operator) throws SQLException {
        Score row = scoreDao.findById(scoreId);
        scoreDao.deleteById(scoreId);
        if (row != null) {
            logDao.write(scoreId, operator, "删除", row.getStudentNo(), row.getStudentName(),
                    row.getCourseName(), row.getTerm(),
                    fmt(row.getRegular(), row.getFinalScore(), row.getTotal()), "（已删除）");
        }
        LogUtil.log(operator, "删除成绩", "成绩记录 id=" + scoreId);
    }

    /** 班级统计：[人数, 平均分, 最高分, 最低分, 及格人数]（按总评），无数据返回 null */
    public double[] stats(int courseId, String term, String className) throws SQLException {
        return scoreDao.courseStats(courseId, term, className);
    }

    /** 某课程某学期各班期末总评原始值（分数段分布用） */
    public double[] rawScores(int courseId, String term, String className) throws SQLException {
        List<Score> list = scoreDao.findByCourseAndClass(courseId, term, className);
        double[] arr = new double[list.size()];
        int n = 0;
        for (Score sc : list) {
            if (sc.getTotal() != null) arr[n++] = sc.getTotal().doubleValue();
        }
        double[] result = new double[n];
        System.arraycopy(arr, 0, result, 0, n);
        return result;
    }

    /** 班级横向对比：各班平均分 */
    public Map<String, Double> compareClasses(int courseId, String term) throws SQLException {
        return scoreDao.classComparison(courseId, term);
    }

    /** 导出成绩 Excel */
    public void exportExcel(List<Score> scores, File file, String operator) throws IOException {
        excelUtil.exportScores(scores, file);
        LogUtil.log(operator, "导出Excel", file.getName() + " 共 " + scores.size() + " 条");
    }

    /** 生成导入模板 */
    public void exportTemplate(File file, String courseName, String term) throws IOException {
        excelUtil.exportTemplate(file, courseName, term);
    }

    /** 从 Excel 导入成绩（期末类型） */
    public ImportResult importExcel(File file, int courseId, String term, String operator)
            throws IOException {
        ImportResult r = excelUtil.importScores(file, courseId, term, operator);
        LogUtil.log(operator, "Excel导入成绩",
                "课程 " + courseId + " 学期 " + term + " 成功 " + r.getSuccessCount()
                        + " 条，失败 " + r.getFailures().size() + " 条");
        return r;
    }
}
