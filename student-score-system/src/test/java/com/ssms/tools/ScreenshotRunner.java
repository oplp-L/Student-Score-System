package com.ssms.tools;

import com.ssms.model.Course;
import com.ssms.model.User;
import com.ssms.service.TeacherService;
import com.ssms.ui.LoginFrame;
import com.ssms.ui.teacher.ScoreEntryDialog;
import com.ssms.ui.admin.AdminMainFrame;
import com.ssms.ui.student.StudentMainFrame;
import com.ssms.ui.teacher.TeacherMainFrame;
import com.ssms.ui.theme.Theme;
import com.ssms.util.ChartUtil;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * 截图辅助工具（生成 docs/screenshots 下的界面截图，不属于系统功能）：
 * 依次打开各界面，渲染为 PNG 保存到 docs/screenshots/ 目录。
 */
public class ScreenshotRunner {

    private static final String OUT = "docs/screenshots";

    public static void main(String[] args) throws Exception {
        new File(OUT).mkdirs();
        Theme.install();
        ChartUtil.applyChineseTheme();

        /* 1. 登录窗口 */
        LoginFrame login = show(new LoginFrame(), "01_login.png", 700);

        /* 2. 学生端（学号 2022010101 陈晨） */
        User stu = new User();
        stu.setUsername("2022010101");
        stu.setRefNo("2022010101");
        stu.setRole(User.ROLE_STUDENT);
        StudentMainFrame student = show(new StudentMainFrame(stu), "02_student_query.png", 1000);

        /* 3. 学生端-成绩分析页签 */
        student.selectPage(1);
        Thread.sleep(800);
        capture(student, "03_student_analysis.png");

        /* 3b. 学生端-我的选课 / 个人成绩单 */
        student.selectPage(2);
        Thread.sleep(700);
        capture(student, "13_student_selection.png");
        student.selectPage(3);
        Thread.sleep(700);
        capture(student, "14_student_transcript.png");

        /* 4. 教师端-我的课程（T001 李明） */
        User tea = new User();
        tea.setUsername("T001");
        tea.setRefNo("T001");
        tea.setRole(User.ROLE_TEACHER);
        TeacherMainFrame teacher = show(new TeacherMainFrame(tea), "04_teacher_my_courses.png", 1000);

        /* 5. 教师端-所有课程（本人课程高亮） */
        teacher.selectPage(1);
        Thread.sleep(500);
        capture(teacher, "05_teacher_all_courses.png");

        /* 6. 教师端-成绩查询 */
        teacher.selectPage(2);
        Thread.sleep(700);
        capture(teacher, "06_teacher_query.png");

        /* 7. 教师端-成绩分析（演示课程固定为 C001 Java语言程序设计，含不及格样例） */
        teacher.selectPage(3);
        Course c001 = null;
        for (Course c : new TeacherService().myCourses(1)) {
            if ("C001".equals(c.getCourseNo())) c001 = c;
        }
        java.lang.reflect.Field boxField = TeacherMainFrame.class.getDeclaredField("anaCourseBox");
        boxField.setAccessible(true);
        @SuppressWarnings("unchecked")
        JComboBox<Course> anaBox = (JComboBox<Course>) boxField.get(teacher);
        anaBox.setSelectedItem(c001);
        java.lang.reflect.Method refresh = TeacherMainFrame.class
                .getDeclaredMethod("refreshAnalysis");
        refresh.setAccessible(true);
        refresh.invoke(teacher);
        Thread.sleep(900);
        capture(teacher, "07_teacher_analysis.png");

        /* 8. 成绩录入对话框（Java语言程序设计） */
        ScoreEntryDialog entry = show(teacher, new ScoreEntryDialog(teacher, tea, c001), 900);
        entry.dispose();

        /* 9. 管理员端-学生管理 */
        User adm = new User();
        adm.setUsername("admin");
        adm.setRole(User.ROLE_ADMIN);
        AdminMainFrame admin = show(new AdminMainFrame(adm), "09_admin_students.png", 1000);

        /* 10. 管理员端-账号管理 */
        admin.selectPage(4);
        Thread.sleep(600);
        capture(admin, "10_admin_accounts.png");

        /* 11. 管理员端-操作日志 */
        admin.selectPage(5);
        Thread.sleep(500);
        capture(admin, "11_admin_log.png");

        /* 11b. 管理员端-学业预警 / 成绩审计 */
        admin.selectPage(6);
        Thread.sleep(600);
        capture(admin, "15_admin_warning.png");
        admin.selectPage(7);
        Thread.sleep(600);
        capture(admin, "16_admin_audit.png");

        /* 12. 管理员端-数据总览 */
        admin.selectPage(8);
        Thread.sleep(1200);
        capture(admin, "12_admin_overview.png");

        login.dispose();
        student.dispose();
        teacher.dispose();
        admin.dispose();
        System.exit(0);
    }

    /** 显示窗口并截图（以组件实际渲染内容为准，不受屏幕 DPI 影响） */
    private static <T extends Window> T show(T w, String name, int ms) throws Exception {
        w.setVisible(true);
        Thread.sleep(ms);
        capture(w, name);
        return w;
    }

    private static ScoreEntryDialog show(Frame owner, ScoreEntryDialog d, int ms) throws Exception {
        d.setVisible(true);
        Thread.sleep(ms);
        capture(d, "08_teacher_score_entry.png");
        return d;
    }

    /** 窗口内容渲染为 PNG；name 为 null 时按顺序自动命名 */
    private static void capture(Window w, String name) throws Exception {
        Thread.sleep(150);
        BufferedImage img = new BufferedImage(w.getWidth(), w.getHeight(), BufferedImage.TYPE_INT_RGB);
        w.printAll(img.getGraphics());
        String file = name != null ? name : String.format("%02d_shot.png", seq++);
        ImageIO.write(img, "png", new File(OUT + "/" + file));
        System.out.println("saved " + file);
    }

    private static int seq = 1;
}
