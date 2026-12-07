package com.ssms.model;

import java.math.BigDecimal;

/**
 * 成绩记录实体（对应 score 表，v2.0：平时 / 期末 / 总评 + 考试类型）。
 * 总评 = 平时 × 权重 + 期末 × (1 - 权重)，权重取自课程表 regular_ratio。
 */
public class Score {
    private Integer id;
    private Integer studentId;
    private Integer courseId;
    private String term;
    private String examType;      // 考试类型：期末 / 补考 / 重修
    private BigDecimal regular;   // 平时成绩 0-100
    private BigDecimal finalScore;// 期末成绩 0-100
    private BigDecimal total;     // 总评成绩（自动计算）

    /* ---- 联查展示字段 ---- */
    private String studentNo;
    private String studentName;
    private String className;
    private String courseNo;
    private String courseName;
    private BigDecimal credit;
    private String teacherName;
    /** 该生该课程该学期的班级名次（学生端展示用，由 Service 计算填充） */
    private Integer classRank;

    public Score() { }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Integer getStudentId() { return studentId; }
    public void setStudentId(Integer studentId) { this.studentId = studentId; }
    public Integer getCourseId() { return courseId; }
    public void setCourseId(Integer courseId) { this.courseId = courseId; }
    public String getTerm() { return term; }
    public void setTerm(String term) { this.term = term; }
    public String getExamType() { return examType; }
    public void setExamType(String examType) { this.examType = examType; }
    public BigDecimal getRegular() { return regular; }
    public void setRegular(BigDecimal regular) { this.regular = regular; }
    public BigDecimal getFinalScore() { return finalScore; }
    public void setFinalScore(BigDecimal finalScore) { this.finalScore = finalScore; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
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
    public Integer getClassRank() { return classRank; }
    public void setClassRank(Integer classRank) { this.classRank = classRank; }

    /** 判定该成绩是否不及格（总评为准；无总评视为未录入） */
    public boolean isFailed() {
        return total != null && total.doubleValue() < 60;
    }
}
