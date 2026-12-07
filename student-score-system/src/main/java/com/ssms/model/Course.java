package com.ssms.model;

import java.math.BigDecimal;

/** 课程实体（对应 course 表，v2.0：课程性质 / 学时 / 平时成绩权重） */
public class Course {
    private Integer id;
    private String courseNo;      // 课程编号
    private String name;          // 课程名称
    private BigDecimal credit;    // 学分
    private Integer hours;        // 学时
    private String type;          // 课程性质：必修 / 选修
    private BigDecimal regularRatio; // 平时成绩权重 0-1（期末权重 = 1-该值）
    private String term;          // 开课学期
    private Integer teacherId;    // 任课教师 id
    private String teacherNo;     // 任课教师工号（联查）
    private String teacherName;   // 任课教师姓名（联查）

    public Course() { }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getCourseNo() { return courseNo; }
    public void setCourseNo(String courseNo) { this.courseNo = courseNo; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BigDecimal getCredit() { return credit; }
    public void setCredit(BigDecimal credit) { this.credit = credit; }
    public Integer getHours() { return hours; }
    public void setHours(Integer hours) { this.hours = hours; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public BigDecimal getRegularRatio() { return regularRatio; }
    public void setRegularRatio(BigDecimal regularRatio) { this.regularRatio = regularRatio; }
    public String getTerm() { return term; }
    public void setTerm(String term) { this.term = term; }
    public Integer getTeacherId() { return teacherId; }
    public void setTeacherId(Integer teacherId) { this.teacherId = teacherId; }
    public String getTeacherNo() { return teacherNo; }
    public void setTeacherNo(String teacherNo) { this.teacherNo = teacherNo; }
    public String getTeacherName() { return teacherName; }
    public void setTeacherName(String teacherName) { this.teacherName = teacherName; }

    /** 按主键判断相等：便于在 JComboBox 中跨列表实例选中同一门课程 */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Course)) return false;
        Course other = (Course) o;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id == null ? super.hashCode() : id.hashCode();
    }
}
