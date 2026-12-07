package com.ssms.model;

import java.math.BigDecimal;

/**
 * 选课记录实体（对应 sc 表，v2.0 新增）。
 * 学生自主选课后才有该课程的成绩资格；教师录入名单来自选课名单。
 */
public class Sc {
    private Integer id;
    private Integer studentId;
    private Integer courseId;
    private String term;
    private String selectedAt;    // 选课时间（yyyy-MM-dd HH:mm:ss）

    /* ---- 联查展示字段 ---- */
    private String studentNo;
    private String studentName;
    private String className;
    private String courseNo;
    private String courseName;
    private BigDecimal credit;
    private String teacherName;   // 任课教师（联查）
    private BigDecimal score;     // 已有总评成绩（可空 = 未录入）

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Integer getStudentId() { return studentId; }
    public void setStudentId(Integer studentId) { this.studentId = studentId; }
    public Integer getCourseId() { return courseId; }
    public void setCourseId(Integer courseId) { this.courseId = courseId; }
    public String getTerm() { return term; }
    public void setTerm(String term) { this.term = term; }
    public String getSelectedAt() { return selectedAt; }
    public void setSelectedAt(String selectedAt) { this.selectedAt = selectedAt; }
    public String getStudentNo() { return studentNo; }
    public void setStudentNo(String studentNo) { this.studentNo = studentNo; }
    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }
    public String getClassName() { return className; }
    public void setClassName(String className) { this.className = className; }
    public String getCourseNo() { return courseNo; }
    public void setCourseNo(String courseNo) { this.courseNo = courseNo; }
    public String getCourseName() { return courseName; }
    public void setCourseName(String courseName) { this.courseName = courseName; }
    public BigDecimal getCredit() { return credit; }
    public void setCredit(BigDecimal credit) { this.credit = credit; }
    public String getTeacherName() { return teacherName; }
    public void setTeacherName(String teacherName) { this.teacherName = teacherName; }
    public BigDecimal getScore() { return score; }
    public void setScore(BigDecimal score) { this.score = score; }
}
