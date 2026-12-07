package com.ssms.service;

import com.ssms.dao.CourseDao;
import com.ssms.dao.ScoreDao;
import com.ssms.dao.ScoreLogDao;
import com.ssms.dao.StudentDao;
import com.ssms.model.Course;
import com.ssms.model.ClassInfo;
import com.ssms.model.Sc;
import com.ssms.model.Score;
import com.ssms.model.ScoreLog;
import com.ssms.model.Student;
import com.ssms.model.User;
import com.ssms.util.SecurityUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.io.File;
import java.io.FileOutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 业务层集成测试 v2.0：连接真实数据库。
 * 种子数据：2 个班级 / 14 名学生 / 4 名教师 / 10 门课程（必修 + 选修、含权重）/ 125 条成绩（含补考样例）。
 * 会写库的用例均自带数据构造与清理，可重复执行。
 */
@DisplayName("业务层集成测试")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ServiceTest {

    private static LoginService loginService;
    private static StudentService studentService;
    private static TeacherService teacherService;
    private static AdminService adminService;
    private static StudentDao studentDao;
    private static ScoreDao scoreDao;
    private static ScoreLogDao logDao;
    private static CourseDao courseDao;

    @BeforeAll
    static void init() {
        loginService = new LoginService();
        studentService = new StudentService();
        teacherService = new TeacherService();
        adminService = new AdminService();
        studentDao = new StudentDao();
        scoreDao = new ScoreDao();
        logDao = new ScoreLogDao();
        courseDao = new CourseDao();
    }

    private static int studentIdOf(String no) throws SQLException {
        Student s = studentDao.findByNo(no);
        assertNotNull(s, "种子学生 " + no + " 应存在");
        return s.getId();
    }

    private static Course courseOf(String no) throws SQLException {
        for (Course c : courseDao.findAll()) {
            if (c.getCourseNo().equals(no)) return c;
        }
        fail("种子课程 " + no + " 应存在");
        return null;
    }

    private static BigDecimal finalTotal(int studentId, int courseId, String term) throws SQLException {
        Score s = scoreDao.findFinalRow(studentId, courseId, term);
        return s == null ? null : s.getTotal();
    }

    // ============================ 登录模块 ============================

    @Test @Order(1) @DisplayName("TC-10 管理员正确密码登录成功")
    void loginAdminOk() { assertNull(loginService.login("admin", "admin123")); }

    @Test @Order(2) @DisplayName("TC-11 教师账号登录成功（工号 T001）")
    void loginTeacherOk() { assertNull(loginService.login("T001", "teacher123")); }

    @Test @Order(3) @DisplayName("TC-12 学生账号登录成功（学号 2022010101）")
    void loginStudentOk() { assertNull(loginService.login("2022010101", "student123")); }

    @Test @Order(4) @DisplayName("TC-13 密码错误被拒绝")
    void loginWrongPassword() { assertEquals("密码错误", loginService.login("admin", "wrong123")); }

    @Test @Order(5) @DisplayName("TC-14 不存在的账号被拒绝")
    void loginNoSuchUser() { assertEquals("账号不存在", loginService.login("no_such_user", "x")); }

    @Test @Order(6) @DisplayName("TC-15 空用户名 / 空密码被拒绝")
    void loginBlank() {
        assertNotNull(loginService.login("", "x"));
        assertNotNull(loginService.login("admin", ""));
    }

    @Test @Order(7) @DisplayName("TC-16 停用账号登录被拒绝，恢复后可登录")
    void loginDisabled() throws SQLException {
        com.ssms.dao.UserDao dao = new com.ssms.dao.UserDao();
        dao.insert("tc16tmp", SecurityUtil.sha256("123456"), User.ROLE_STUDENT, null);
        dao.updateStatus("tc16tmp", 0);
        assertEquals("账号已停用，请联系管理员", loginService.login("tc16tmp", "123456"));
        dao.updateStatus("tc16tmp", 1);
        assertNull(loginService.login("tc16tmp", "123456"));
        dao.deleteByUsername("tc16tmp");
    }

    @Test @Order(8) @DisplayName("TC-17 修改密码：三种失败 + 成功后新密码可登录")
    void changePassword() throws SQLException {
        com.ssms.dao.UserDao dao = new com.ssms.dao.UserDao();
        dao.insert("tc17tmp", SecurityUtil.sha256("old123"), User.ROLE_STUDENT, null);
        assertEquals("两次输入的新密码不一致",
                loginService.changePassword("tc17tmp", "old123", "new123", "new456"));
        assertEquals("原密码错误",
                loginService.changePassword("tc17tmp", "bad-old", "new123", "new123"));
        assertEquals("新密码长度不能少于 6 位",
                loginService.changePassword("tc17tmp", "old123", "123", "123"));
        assertNull(loginService.changePassword("tc17tmp", "old123", "new456", "new456"));
        assertNull(loginService.login("tc17tmp", "new456"));
        dao.deleteByUsername("tc17tmp");
    }

    // ============================ 学生端 ============================

    @Test @Order(10) @DisplayName("TC-18 学号查询学生档案（2022010101 陈晨·信管2201）")
    void findStudent() throws SQLException {
        Student s = studentService.findMe("2022010101");
        assertEquals("陈晨", s.getName());
        assertEquals("信管2201", s.getClassName());
        assertEquals("在读", s.getStatus());
    }

    @Test @Order(11) @DisplayName("TC-19 学生某学期成绩条数（选课决定，陈晨 5 门）")
    void studentTermScores() throws SQLException {
        List<Score> scores = studentService.myScores(studentIdOf("2022010101"),
                "2025-2026-1", null, "期末");
        assertEquals(5, scores.size());
    }

    @Test @Order(12) @DisplayName("TC-20 学生概览：平均总评 / GPA / 排名 / 班级人数")
    void studentSummary() throws SQLException {
        StudentService.Summary s = studentService.summary(studentIdOf("2022010101"), "2025-2026-1");
        assertTrue(s.average >= 0 && s.average <= 100);
        assertTrue(s.gpa >= 0 && s.gpa <= 4.0);
        assertTrue(s.rank >= 1 && s.rank <= s.total, "排名应在 1-" + s.total + " 内");
        assertEquals(8, s.total, "信管2201 参与排名 8 人");
    }

    @Test @Order(13) @DisplayName("TC-21 不及格提醒：赵磊补考通过的高数自动消除")
    void failedCourses() throws SQLException {
        List<Score> failed = studentService.myFailedCourses(studentIdOf("2022010103"));
        assertTrue(failed.stream().noneMatch(f -> "高等数学".equals(f.getCourseName())),
                "高等数学已补考通过（67 分），不应出现在未通过名单");
    }

    @Test @Order(14) @DisplayName("TC-22 学期趋势：陈晨有两个学期数据")
    void termTrend() throws SQLException {
        Map<String, Double> trend = studentService.myTermTrend(studentIdOf("2022010101"));
        assertEquals(2, trend.size());
    }

    @Test @Order(15) @DisplayName("TC-23 单科班级排名：名次与班级人数自洽")
    void courseRank() throws SQLException {
        Course c = courseOf("C001");
        int[] rk = scoreDao.courseRank(studentIdOf("2022010101"), c.getId(), c.getTerm());
        assertNotNull(rk, "陈晨已选 Java 且有成绩，应有单科排名");
        assertTrue(rk[0] >= 1 && rk[0] <= rk[1], "名次应在 1-人数 内");
    }

    @Test @Order(16) @DisplayName("TC-24 学业预警：赵磊为红色预警且挂科≥2 门")
    void warning() throws SQLException {
        StudentService.Warning w = studentService.myWarning(studentIdOf("2022010103"));
        assertEquals("红色预警", w.level);
        assertTrue(w.failedCount >= 2);
    }

    @Test @Order(17) @DisplayName("TC-25 个人成绩单：按学期分组且各学期条数与查询一致")
    void transcript() throws SQLException {
        int sid = studentIdOf("2022010101");
        Map<String, List<Score>> tr = studentService.transcript(sid);
        assertEquals(2, tr.size());
        for (Map.Entry<String, List<Score>> e : tr.entrySet()) {
            List<Score> byTerm = studentService.myScores(sid, e.getKey(), null, "期末");
            assertEquals(byTerm.size(), e.getValue().size(), e.getKey() + " 条数应一致");
        }
    }

    @Test @Order(18) @DisplayName("TC-26 选课：可选课程 / 选课 / 退课全流程")
    void selectionFlow() throws SQLException {
        int sid = studentIdOf("2022010101");
        String term = "2025-2026-1";
        List<Course> selectable = studentService.selectableCourses(sid, term);
        assertFalse(selectable.isEmpty(), "应存在未选课程");

        /* 选一门 */
        Course target = selectable.get(0);
        com.ssms.dao.ScDao scDao = new com.ssms.dao.ScDao();
        assertFalse(scDao.exists(sid, target.getId(), term));
        scDao.insert(sid, target.getId(), term);
        assertTrue(scDao.exists(sid, target.getId(), term));

        /* 已有成绩的课程不可退（C001 有成绩） */
        Course c001 = courseOf("C001");
        assertFalse(scDao.deleteIfNoScore(sid, c001.getId(), term), "已有成绩的课程不可退课");

        /* 退掉刚选的（无成绩） */
        assertTrue(scDao.deleteIfNoScore(sid, target.getId(), term));
        assertFalse(scDao.exists(sid, target.getId(), term));
    }

    @Test @Order(19) @DisplayName("TC-27 已有成绩课程退课被拒")
    void dropWithScoreRejected() throws SQLException {
        Course c = courseOf("C002");
        int sid = studentIdOf("2022010102");
        com.ssms.dao.ScDao scDao = new com.ssms.dao.ScDao();
        if (!scDao.exists(sid, c.getId(), c.getTerm())) {
            scDao.insert(sid, c.getId(), c.getTerm());
        }
        BigDecimal before = finalTotal(sid, c.getId(), c.getTerm());
        scoreDao.upsert(sid, c.getId(), c.getTerm(), "期末",
                new BigDecimal("80"), new BigDecimal("75"), new BigDecimal("76.5"));
        assertFalse(scDao.deleteIfNoScore(sid, c.getId(), c.getTerm()), "已有成绩必须拒绝退课");
        if (before != null) {
            scoreDao.upsert(sid, c.getId(), c.getTerm(), "期末", before, before, before);
        }
    }

    // ============================ 教师端 ============================

    @Test @Order(20) @DisplayName("TC-28 教师任教课程（李明 T001 共 3 门）")
    void teacherCourses() throws SQLException {
        List<Course> mine = teacherService.myCourses(1);
        assertEquals(3, mine.size());
        Set<String> nos = new java.util.HashSet<>();
        for (Course c : mine) nos.add(c.getCourseNo());
        assertTrue(nos.contains("C001") && nos.contains("C004") && nos.contains("C103"));
    }

    @Test @Order(21) @DisplayName("TC-29 录入名单来自选课表（C001 共 11 人）")
    void entryListFromSc() throws SQLException {
        Course c = courseOf("C001");
        List<Sc> list = teacherService.entryList(c.getId(), c.getTerm());
        assertEquals(11, list.size(), "选课人数 = 14 - 3 个排除组合 = 11");
    }

    @Test @Order(22) @DisplayName("TC-30 添加选课：跳过已选、重复添加幂等")
    void addStudentsToCourse() throws SQLException {
        Course c = courseOf("C004");   // 陈晨种子未选（(1+4)%5=0 被排除）
        String term = c.getTerm();
        int sid = studentIdOf("2022010101");
        com.ssms.dao.ScDao scDao = new com.ssms.dao.ScDao();
        assertFalse(scDao.exists(sid, c.getId(), term), "种子数据中陈晨未选 C004");
        int added = teacherService.addStudentsToCourse(
                java.util.Arrays.asList(sid, sid), c.getId(), term);
        assertEquals(1, added, "同一学生重复添加只计一次");
        assertTrue(scDao.exists(sid, c.getId(), term));
        assertTrue(scDao.deleteIfNoScore(sid, c.getId(), term), "无成绩可退");
    }

    @Test @Order(23) @DisplayName("TC-31 批量录入校验：越界 / 不存在学号被拒且不写库")
    void saveScoresRejected() throws SQLException {
        Course c = courseOf("C001");
        int sid = studentIdOf("2022010201");
        BigDecimal before = finalTotal(sid, c.getId(), c.getTerm());
        LinkedHashMap<String, String[]> entries = new LinkedHashMap<>();
        entries.put("2022010201", new String[]{"101", "90"});        // 平时越界
        entries.put("2099999999", new String[]{"80", "80"});         // 学号不存在
        List<String> errors = teacherService.saveScores(c.getId(), c.getTerm(),
                entries, "T001");
        assertEquals(2, errors.size());
        assertEquals(before, finalTotal(sid, c.getId(), c.getTerm()), "校验失败不写库");
    }

    @Test @Order(24) @DisplayName("TC-32 批量录入成功 + 权重总评 + 审计留痕")
    void saveScoresOkWithAudit() throws SQLException {
        Course c = courseOf("C001");   // 权重 0.30
        int sid = studentIdOf("2022010102");
        BigDecimal before = finalTotal(sid, c.getId(), c.getTerm());
        int logsBefore = logDao.count();

        LinkedHashMap<String, String[]> entries = new LinkedHashMap<>();
        entries.put("2022010102", new String[]{"80", "90"});
        assertTrue(teacherService.saveScores(c.getId(), c.getTerm(), entries, "T001").isEmpty());

        /* 总评 = 80×0.3 + 90×0.7 = 87.0 */
        assertEquals(0, finalTotal(sid, c.getId(), c.getTerm())
                .compareTo(new BigDecimal("87.0")));
        /* 审计留痕：日志数增加且包含该生 */
        assertTrue(logDao.count() > logsBefore, "审计记录应增加");
        List<ScoreLog> recent = logDao.findRecent("T001", 50);
        assertTrue(recent.stream().anyMatch(l ->
                        l.getStudentNo().equals("2022010102") && "修改".equals(l.getAction())),
                "应存在该生的修改留痕");

        /* 恢复原值 */
        scoreDao.upsert(sid, c.getId(), c.getTerm(), "期末", before,
                before, before);
    }

    @Test @Order(25) @DisplayName("TC-33 修改成绩边界值 0 / 100 合法，100.5 拒绝")
    void updateScoreBoundary() throws SQLException {
        Course c = courseOf("C001");
        int sid = studentIdOf("2022010105");
        BigDecimal before = finalTotal(sid, c.getId(), c.getTerm());
        scoreDao.upsert(sid, c.getId(), c.getTerm(), "期末",
                new BigDecimal("80"), new BigDecimal("80"), new BigDecimal("80"));
        List<Score> list = scoreDao.findFinalByCourse(c.getId(), c.getTerm());
        int targetId = -1;
        for (Score sc : list) {
            if (sc.getStudentId() == sid) targetId = sc.getId();
        }
        assertTrue(targetId > 0);
        assertNull(teacherService.updateScore(targetId, "0", "100", "T001"));
        assertEquals(0, finalTotal(sid, c.getId(), c.getTerm())
                .compareTo(new BigDecimal("70.0")), "0×0.3+100×0.7=70.0");
        assertNotNull(teacherService.updateScore(targetId, "100.5", "90", "T001"));
        assertNotNull(teacherService.updateScore(targetId, "nine", "90", "T001"));
        scoreDao.upsert(sid, c.getId(), c.getTerm(), "期末", before, before, before);
    }

    @Test @Order(26) @DisplayName("TC-34 班级统计：人数 / 及格率自洽（按总评）")
    void courseStats() throws SQLException {
        Course c = courseOf("C001");
        double[] st = teacherService.stats(c.getId(), c.getTerm(), null);
        assertEquals(11, (int) st[0], "C001 选课 11 人有期末成绩");
        double[] raw = teacherService.rawScores(c.getId(), c.getTerm(), null);
        assertEquals(11, raw.length);
        int pass = 0;
        for (double v : raw) if (v >= 60) pass++;
        assertEquals(pass, (int) st[4], "及格人数应与原始值一致");
        assertTrue(st[2] >= st[1] && st[1] >= st[3], "最高 ≥ 平均 ≥ 最低");
    }

    @Test @Order(27) @DisplayName("TC-35 班级横向对比：C001 两个班都有平均分")
    void classComparison() throws SQLException {
        Course c = courseOf("C001");
        Map<String, Double> cmp = teacherService.compareClasses(c.getId(), c.getTerm());
        assertTrue(cmp.containsKey("信管2201") && cmp.containsKey("信管2202"));
    }

    @Test @Order(28) @DisplayName("TC-36 班级排名：并列同名次（整学期压成 80 验证）")
    void classRankingWithTie() throws SQLException {
        int s1 = studentIdOf("2022010105");
        int s2 = studentIdOf("2022010106");
        /* 记录两名学生 2024-2025-2 学期全部期末成绩，用于恢复 */
        List<Object[]> backup = new java.util.ArrayList<>();
        for (Score sc : scoreDao.find(s1, "2024-2025-2", null, null, "期末")) {
            backup.add(new Object[]{sc.getId(), sc.getRegular(), sc.getFinalScore(), sc.getTotal()});
        }
        for (Score sc : scoreDao.find(s2, "2024-2025-2", null, null, "期末")) {
            backup.add(new Object[]{sc.getId(), sc.getRegular(), sc.getFinalScore(), sc.getTotal()});
        }
        /* 两名学生整学期所有课程压成 80 → 平均分相同 → 名次并列 */
        for (Object[] b : backup) {
            scoreDao.upsert(scoreDao.findById((Integer) b[0]).getStudentId(),
                    scoreDao.findById((Integer) b[0]).getCourseId(),
                    scoreDao.findById((Integer) b[0]).getTerm(),
                    "期末", new BigDecimal("80"), new BigDecimal("80"), new BigDecimal("80.0"));
        }
        List<Object[]> ranking = scoreDao.classRanking("信管2201", "2024-2025-2");
        int rank1 = -1, rank2 = -1;
        for (Object[] r : ranking) {
            if (r[0].equals("2022010105")) rank1 = (Integer) r[3];
            if (r[0].equals("2022010106")) rank2 = (Integer) r[3];
        }
        assertTrue(rank1 >= 1);
        assertEquals(rank1, rank2, "整学期总评相同的两名学生名次应并列");
        /* 按记录恢复 */
        for (Object[] b : backup) {
            Score sc = scoreDao.findById((Integer) b[0]);
            scoreDao.upsert(sc.getStudentId(), sc.getCourseId(), sc.getTerm(), "期末",
                    (BigDecimal) b[1], (BigDecimal) b[2], (BigDecimal) b[3]);
        }
    }

    @Test @Order(29) @DisplayName("TC-37 补考记录：赵磊高数补考 67 分在列")
    void makeupList() throws SQLException {
        Course c = courseOf("C005");
        List<Score> mk = teacherService.makeupScores(c.getId(), c.getTerm());
        assertTrue(mk.stream().anyMatch(s ->
                        s.getStudentNo().equals("2022010103") && "补考".equals(s.getExamType())),
                "应包含赵磊的补考记录");
    }

    // ============================ Excel 导入导出 ============================

    @Test @Order(30) @DisplayName("TC-38 导出 Excel：行数 = 成绩数 + 表头，含考试类型列")
    void exportExcel() throws Exception {
        Course c = courseOf("C001");
        List<Score> scores = teacherService.courseScores(c.getId(), c.getTerm());
        File f = Files.createTempFile("export", ".xlsx").toFile();
        f.deleteOnExit();
        teacherService.exportExcel(scores, f, "T001");
        try (org.apache.poi.ss.usermodel.Workbook wb =
                     org.apache.poi.ss.usermodel.WorkbookFactory.create(f)) {
            Sheet sheet = wb.getSheetAt(0);
            assertEquals(scores.size() + 1, sheet.getLastRowNum() + 1);
            assertEquals("学号", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("考试类型", sheet.getRow(0).getCell(7).getStringCellValue());
            assertEquals("总评", sheet.getRow(0).getCell(10).getStringCellValue());
        }
    }

    @Test @Order(31) @DisplayName("TC-39 导入 Excel：2 成功 + 3 失败，明细准确且留痕")
    void importExcelMixed() throws Exception {
        Course c = courseOf("C001");
        int sidHe = studentIdOf("2022010202");
        BigDecimal beforeHe = finalTotal(sidHe, c.getId(), c.getTerm());
        int logsBefore = logDao.count();

        File f = Files.createTempFile("import", ".xlsx").toFile();
        f.deleteOnExit();
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("导入模板");
            Row head = sheet.createRow(0);
            head.createCell(0).setCellValue("学号");
            head.createCell(1).setCellValue("平时成绩");
            head.createCell(2).setCellValue("期末成绩");
            sheet.createRow(1).createCell(0).setCellValue("2022010202");   // 合法 1
            sheet.getRow(1).createCell(1).setCellValue(88);
            sheet.getRow(1).createCell(2).setCellValue(77);
            sheet.createRow(2).createCell(0).setCellValue("2022010204");   // 合法 2
            sheet.getRow(2).createCell(1).setCellValue(70);
            sheet.getRow(2).createCell(2).setCellValue(73.5);
            sheet.createRow(3).createCell(0).setCellValue("2099999999");   // 学号不存在
            sheet.getRow(3).createCell(1).setCellValue(80);
            sheet.getRow(3).createCell(2).setCellValue(80);
            sheet.createRow(4).createCell(0).setCellValue("2022010203");   // 越界
            sheet.getRow(4).createCell(1).setCellValue(105);
            sheet.getRow(4).createCell(2).setCellValue(80);
            sheet.createRow(5).createCell(0).setCellValue("2022010202");   // 重复
            sheet.getRow(5).createCell(1).setCellValue(90);
            sheet.getRow(5).createCell(2).setCellValue(90);
            try (FileOutputStream os = new FileOutputStream(f)) {
                wb.write(os);
            }
        }
        ImportResult r = teacherService.importExcel(f, c.getId(), c.getTerm(), "T001");
        assertEquals(2, r.getSuccessCount());
        assertEquals(3, r.getFailures().size());
        String report = r.report();
        assertTrue(report.contains("2022010202") && report.contains("重复"), "应提示重复录入");
        assertTrue(report.contains("2099999999") && report.contains("不存在"), "应提示学号不存在");
        assertTrue(report.contains("105") && report.contains("0-100"), "应提示成绩越界");
        assertTrue(logDao.count() >= logsBefore + 2, "合法行应写入审计");

        /* 恢复原值 */
        BigDecimal he = beforeHe == null ? new BigDecimal("76.0") : beforeHe;
        scoreDao.upsert(sidHe, c.getId(), c.getTerm(), "期末", he, he, he);
        for (Score sc : scoreDao.findFinalByCourse(c.getId(), c.getTerm())) {
            if (sc.getStudentNo().equals("2022010204")) {
                BigDecimal v = new BigDecimal("76.0");
                scoreDao.upsert(sc.getStudentId(), c.getId(), c.getTerm(), "期末", v, v, v);
            }
        }
    }

    @Test @Order(32) @DisplayName("TC-40 导入空文件给出友好提示")
    void importEmptyFile() throws Exception {
        File f = Files.createTempFile("empty", ".xlsx").toFile();
        f.deleteOnExit();
        try (Workbook wb = new XSSFWorkbook();
             FileOutputStream os = new FileOutputStream(f)) {
            wb.write(os);
        }
        ImportResult r = teacherService.importExcel(f, courseOf("C001").getId(),
                courseOf("C001").getTerm(), "T001");
        assertEquals(0, r.getSuccessCount());
        assertFalse(r.getFailures().isEmpty());
    }

    // ============================ 管理员端 ============================

    @Test @Order(40) @DisplayName("TC-41 新增学生重复学号被拒绝")
    void addDuplicateStudent() throws SQLException {
        Student s = new Student("2022010101", "测试", "男", 1, "在读", "");
        assertNotNull(adminService.addStudent(s, "admin"));
    }

    @Test @Order(41) @DisplayName("TC-42 新增学生自动开号，删除学生事务级联清理")
    void addAndDeleteStudent() throws SQLException {
        Student s = new Student("2099999901", "临时学生", "女", 1, "在读", "123456");
        assertNull(adminService.addStudent(s, "admin"));
        assertNull(loginService.login("2099999901", AdminService.INIT_PASSWORD));
        assertNull(adminService.deleteStudent("2099999901", "admin"));
        assertNull(studentDao.findByNo("2099999901"));
        assertNull(new com.ssms.dao.UserDao().findByUsername("2099999901"));
    }

    @Test @Order(42) @DisplayName("TC-43 新增课程：重复编号 / 非法学分 / 非法权重被拒绝")
    void addCourse() throws SQLException {
        Course dup = new Course();
        dup.setCourseNo("C001"); dup.setName("重复");
        dup.setCredit(new BigDecimal("2.0")); dup.setHours(32);
        dup.setType("必修"); dup.setRegularRatio(new BigDecimal("0.30"));
        dup.setTerm("2025-2026-1");
        assertNotNull(adminService.addCourse(dup, "admin"), "重复编号应报错");

        Course bad = new Course();
        bad.setCourseNo("C998"); bad.setName("非法学分");
        bad.setCredit(new BigDecimal("0")); bad.setHours(32);
        bad.setType("必修"); bad.setRegularRatio(new BigDecimal("0.30"));
        bad.setTerm("2025-2026-1");
        assertNotNull(adminService.addCourse(bad, "admin"), "学分 0 应报错");

        Course ok = new Course();
        ok.setCourseNo("C998"); ok.setName("软件工程导论");
        ok.setCredit(new BigDecimal("2.5")); ok.setHours(40);
        ok.setType("选修"); ok.setRegularRatio(new BigDecimal("0.50"));
        ok.setTerm("2025-2026-1"); ok.setTeacherId(1);
        assertNull(adminService.addCourse(ok, "admin"));

        Course badRatio = new Course();
        badRatio.setCourseNo("C997"); badRatio.setName("非法权重");
        badRatio.setCredit(new BigDecimal("2")); badRatio.setHours(32);
        badRatio.setType("必修"); badRatio.setRegularRatio(new BigDecimal("1.50"));
        badRatio.setTerm("2025-2026-1");
        assertNotNull(adminService.addCourse(badRatio, "admin"), "权重 >1 应报错");
        assertNull(adminService.deleteCourse("C998", "admin"));
    }

    @Test @Order(43) @DisplayName("TC-44 保护规则：有成绩课程禁删，有课教师禁删")
    void deleteProtection() throws SQLException {
        assertNotNull(adminService.deleteCourse("C001", "admin"));
        assertNotNull(adminService.deleteTeacher("T001", "admin"));
    }

    @Test @Order(44) @DisplayName("TC-45 班级管理：新增 / 重命名 / 删除保护 / 删除空班")
    void classCrud() throws SQLException {
        ClassInfo c = new ClassInfo("TC45班", "2026级", "测试专业");
        assertNull(adminService.addClass(c, "admin"));
        ClassInfo saved = null;
        for (ClassInfo ci : adminService.classes()) {
            if ("TC45班".equals(ci.getName())) saved = ci;
        }
        assertNotNull(saved);
        assertNull(adminService.renameClass(saved.getId(), "TC45班B", "admin"));
        /* 删除非空班级被拒（信管2201 有学生） */
        ClassInfo full = null;
        for (ClassInfo ci : adminService.classes()) {
            if ("信管2201".equals(ci.getName())) full = ci;
        }
        assertNotNull(adminService.deleteClass(full.getId(), "admin"), "有学生的班级应拒绝删除");
        /* 删除空班级成功 */
        ClassInfo renamed = null;
        for (ClassInfo ci : adminService.classes()) {
            if ("TC45班B".equals(ci.getName())) renamed = ci;
        }
        assertNull(adminService.deleteClass(renamed.getId(), "admin"));
    }

    @Test @Order(45) @DisplayName("TC-46 学业预警名单：2 门挂科红色预警、1 门学业提示")
    void warningList() throws SQLException {
        /* 自建夹具：临时学生，两门课程期末不及格 */
        Student tmp = new Student("2099999902", "预警测试", "男", 1, "在读", "");
        assertNull(adminService.addStudent(tmp, "admin"));
        int sid = studentIdOf("2099999902");
        Course c1 = courseOf("C101");
        Course c2 = courseOf("C102");
        scoreDao.upsert(sid, c1.getId(), c1.getTerm(), "期末",
                new BigDecimal("40"), new BigDecimal("45"), new BigDecimal("43.5"));
        scoreDao.upsert(sid, c2.getId(), c2.getTerm(), "期末",
                new BigDecimal("42"), new BigDecimal("48"), new BigDecimal("46.2"));

        List<Object[]> rows = adminService.warningList();
        boolean found = false;
        for (Object[] r : rows) {
            if (r[0].equals("2099999902")) {
                found = true;
                assertEquals(2, r[3], "应统计到 2 门未通过");
                assertEquals("红色预警", r[5], "2 门未通过应为红色预警");
            }
        }
        assertTrue(found, "预警名单应包含临时学生");

        /* 删除临时学生（事务级联清理成绩与审计），预警名单同步消除 */
        assertNull(adminService.deleteStudent("2099999902", "admin"));
        for (Object[] r : adminService.warningList()) {
            assertNotEquals("2099999902", r[0], "删除学生后预警名单应同步消除");
        }
    }

    @Test @Order(46) @DisplayName("TC-47 成绩审计：录入 / 修改 / 删除均有留痕")
    void auditTrail() throws SQLException {
        /* 自建夹具：临时学生 → 选课 → 录入 → 修改 → 删除，三类动作全部留痕 */
        Student tmp = new Student("2099999903", "审计测试", "男", 1, "在读", "");
        assertNull(adminService.addStudent(tmp, "admin"));
        int sid = studentIdOf("2099999903");
        Course c = courseOf("C104");
        com.ssms.dao.ScDao scDao = new com.ssms.dao.ScDao();
        scDao.insert(sid, c.getId(), c.getTerm());

        /* 通过业务路径录入（saveScores），才会产生“录入”审计留痕 */
        LinkedHashMap<String, String[]> first = new LinkedHashMap<>();
        first.put("2099999903", new String[]{"70", "75"});
        assertTrue(teacherService.saveScores(c.getId(), c.getTerm(), first, "T001").isEmpty(),
                "业务路径录入应成功");
        Score row = scoreDao.findFinalRow(sid, c.getId(), c.getTerm());
        teacherService.updateScore(row.getId(), "80", "85", "T001");
        teacherService.deleteScore(row.getId(), "T001");

        List<ScoreLog> logs = logDao.findRecent("T001", 50);
        assertTrue(logs.stream().anyMatch(l -> l.getScoreId().equals(row.getId())
                && "录入".equals(l.getAction())), "应存在录入留痕");
        assertTrue(logs.stream().anyMatch(l -> l.getScoreId().equals(row.getId())
                && "修改".equals(l.getAction())), "应存在修改留痕");
        assertTrue(logs.stream().anyMatch(l -> l.getScoreId().equals(row.getId())
                && "删除".equals(l.getAction())), "应存在删除留痕");
        assertNull(adminService.deleteStudent("2099999903", "admin"));
    }

    @Test @Order(50) @DisplayName("TC-51 操作日志：记录后可读取")
    void operationLog() {
        com.ssms.util.LogUtil.log("junit", "测试动作", "写入日志测试");
        assertTrue(adminService.readLog().contains("[junit] 测试动作"));
    }

    @Test @Order(51) @DisplayName("TC-52 总评权重计算（30% / 50% / 边界）")
    void calcTotalWeights() {
        assertEquals(0, TeacherService.calcTotal(
                new BigDecimal("80"), new BigDecimal("90"), new BigDecimal("0.30"))
                .compareTo(new BigDecimal("87.0")));
        assertEquals(0, TeacherService.calcTotal(
                new BigDecimal("70"), new BigDecimal("80"), new BigDecimal("0.50"))
                .compareTo(new BigDecimal("75.0")));
        assertEquals(0, TeacherService.calcTotal(
                new BigDecimal("60"), new BigDecimal("100"), new BigDecimal("0"))
                .compareTo(new BigDecimal("100.0")));
        assertEquals(0, TeacherService.calcTotal(
                new BigDecimal("90"), new BigDecimal("60"), new BigDecimal("1"))
                .compareTo(new BigDecimal("90.0")));
    }
}
