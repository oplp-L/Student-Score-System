package com.ssms.tools;

import com.ssms.dao.ScDao;
import com.ssms.model.Course;
import com.ssms.model.Sc;
import com.ssms.model.Score;
import com.ssms.service.StudentService;
import com.ssms.service.TeacherService;
import com.ssms.util.DbGuard;
import com.ssms.util.ScoreRule;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * 交互冒烟测试（非 JUnit，直接调用业务入口模拟界面操作）：
 * 逐项验证选课 / 退课 / 成绩录入 / 权重总评 / 审计留痕 / 预警 / 导出备份等
 * 真实点击路径，输出 PASS / FAIL 明细。
 */
public class InteractionSmokeTest {

    private static int pass = 0;
    private static int fail = 0;

    public static void main(String[] args) throws Exception {
        System.out.println("=== 数据库自检 ===");
        check("MySQL 可连接", DbGuard.pingServer());
        check("8 张表齐全", DbGuard.schemaOk());

        StudentService ss = new StudentService();
        TeacherService ts = new TeacherService();
        ScDao scDao = new ScDao();

        int studentId = ss.findMe("2022010101").getId();
        System.out.println("\n=== 学生端：选课 / 退课 ===");
        List<Course> selectable = ss.selectableCourses(studentId, "2025-2026-1");
        check("可选课程非空", !selectable.isEmpty());
        Course target = selectable.get(0);
        check("目标课程未选（前置条件）", !scDao.exists(studentId, target.getId(), "2025-2026-1"));
        scDao.insert(studentId, target.getId(), "2025-2026-1");
        check("选课成功", scDao.exists(studentId, target.getId(), "2025-2026-1"));
        List<Sc> mine = ss.mySelections(studentId);
        check("已选列表包含新课", mine.stream().anyMatch(s -> s.getCourseId() == target.getId()));
        check("该课程无成绩，可退课", scDao.deleteIfNoScore(studentId, target.getId(), "2025-2026-1"));
        check("退课后不再出现在已选列表",
                ss.mySelections(studentId).stream().noneMatch(s -> s.getCourseId() == target.getId()));

        Course withScore = null;
        for (Course c : ts.allCourses()) {
            if ("C001".equals(c.getCourseNo())) withScore = c;
        }
        check("有成绩课程禁止退课",
                withScore != null
                        && !scDao.deleteIfNoScore(studentId, withScore.getId(), withScore.getTerm()));

        System.out.println("\n=== 学生端：查询 / 统计 / 预警 / 成绩单 ===");
        List<Score> scores = ss.myScores(studentId, "2025-2026-1", null, "期末");
        check("成绩查询返回数据", !scores.isEmpty());
        check("单科班名次已填充", scores.stream().anyMatch(s -> s.getClassRank() != null));
        StudentService.Summary sum = ss.summary(studentId, "2025-2026-1");
        check("GPA 在 0-4 之间", sum.gpa >= 0 && sum.gpa <= 4.0);
        check("班级排名有效", sum.rank >= 1 && sum.rank <= sum.total);
        check("学业预警等级有效",
                java.util.Arrays.asList("红色预警", "学业提示", "无").contains(ss.myWarning(studentId).level));
        check("成绩单按学期分组", ss.transcript(studentId).size() >= 2);

        System.out.println("\n=== 教师端：录入 / 权重总评 / 审计 ===");
        int targetStudent = ss.findMe("2022010102").getId();
        /* 记录保存前的完整成绩行，结束时恢复，保证冒烟测试可重复执行 */
        BigDecimal oldReg = null, oldFin = null;
        for (Score s : ts.courseScores(withScore.getId(), withScore.getTerm())) {
            if (s.getStudentId() == targetStudent) {
                oldReg = s.getRegular();
                oldFin = s.getFinalScore();
            }
        }
        LinkedHashMap<String, String[]> entries = new LinkedHashMap<>();
        /* 第一轮写入 70/80，第二轮写入 85/95：两轮互相对比，无论库里当前是什么值都能验证“确实写入了新成绩” */
        entries.put("2022010102", new String[]{"70", "80"});
        check("批量保存成功（70/80）",
                ts.saveScores(withScore.getId(), withScore.getTerm(), entries, "T001").isEmpty());
        BigDecimal mid = null;
        for (Score s : ts.courseScores(withScore.getId(), withScore.getTerm())) {
            if (s.getStudentId() == targetStudent) mid = s.getTotal();
        }
        check("权重总评计算正确（70*0.3+80*0.7=77.0）",
                mid != null && mid.compareTo(new BigDecimal("77.0")) == 0);

        entries.put("2022010102", new String[]{"85", "95"});
        check("批量保存成功（85/95）",
                ts.saveScores(withScore.getId(), withScore.getTerm(), entries, "T001").isEmpty());
        BigDecimal after = null;
        for (Score s : ts.courseScores(withScore.getId(), withScore.getTerm())) {
            if (s.getStudentId() == targetStudent) after = s.getTotal();
        }
        check("权重总评计算正确（85*0.3+95*0.7=92.0）",
                after != null && after.compareTo(new BigDecimal("92.0")) == 0);
        check("两轮写入总评确实变化（77.0 → 92.0）", mid.compareTo(after) != 0);

        LinkedHashMap<String, String[]> bad = new LinkedHashMap<>();
        bad.put("2022010102", new String[]{"101", "90"});
        check("越界成绩被拒绝",
                !ts.saveScores(withScore.getId(), withScore.getTerm(), bad, "T001").isEmpty());
        check("ScoreRule 拒绝非数字",
                throwsExpected(() -> ScoreRule.parse("abc")));

        double[] stats = ts.stats(withScore.getId(), withScore.getTerm(), null);
        check("统计返回人数/平均/最高/最低/及格数",
                stats != null && stats.length == 5 && stats[0] > 0);
        check("班级对比非空", !ts.compareClasses(withScore.getId(), withScore.getTerm()).isEmpty());

        /* 恢复保存前的成绩（按权重重算总评），下次冒烟仍可重复执行 */
        if (oldReg != null && oldFin != null) {
            new com.ssms.dao.ScoreDao().upsert(targetStudent, withScore.getId(), withScore.getTerm(),
                    "期末", oldReg, oldFin,
                    com.ssms.service.TeacherService.calcTotal(oldReg, oldFin, withScore.getRegularRatio()));
        }

        System.out.println("\n=== 管理员端：预警 / 审计 / 备份 ===");
        com.ssms.service.AdminService as = new com.ssms.service.AdminService();
        check("预警名单可查询", as.warningList() != null);
        java.io.File backup = java.io.File.createTempFile("smoke-backup", ".xlsx");
        as.backup(backup, "SMOKE");
        check("全库备份生成文件", backup.isFile() && backup.length() > 1000);
        try (org.apache.poi.ss.usermodel.Workbook wb =
                     org.apache.poi.ss.usermodel.WorkbookFactory.create(backup)) {
            check("备份含 8 个 Sheet", wb.getNumberOfSheets() == 8);
        }
        backup.delete();
        check("审计记录可查询", as.auditLog(null, 100) != null);
        check("账号可枚举", as.accounts().size() >= 19);

        System.out.println("\n=== 结果 ===");
        System.out.println("PASS = " + pass + ", FAIL = " + fail);
        System.exit(fail == 0 ? 0 : 1);
    }

    private static boolean throwsExpected(Runnable r) {
        try {
            r.run();
            return false;
        } catch (RuntimeException e) {
            return true;
        }
    }

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "[PASS] " : "[FAIL] ") + name);
        if (ok) pass++;
        else fail++;
    }
}
