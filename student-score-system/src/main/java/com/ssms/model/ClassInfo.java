package com.ssms.model;

/**
 * 班级实体（对应 class 表，v2.0 新增：班级实体化）。
 */
public class ClassInfo {
    private Integer id;
    private String name;       // 班级名称
    private String grade;      // 年级，如 2022 级
    private String major;      // 专业
    private Integer headTeacherId;   // 班主任教师 id
    private String headTeacherName;  // 班主任姓名（联查）

    public ClassInfo() { }

    public ClassInfo(String name, String grade, String major) {
        this.name = name;
        this.grade = grade;
        this.major = major;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getGrade() { return grade; }
    public void setGrade(String grade) { this.grade = grade; }
    public String getMajor() { return major; }
    public void setMajor(String major) { this.major = major; }
    public Integer getHeadTeacherId() { return headTeacherId; }
    public void setHeadTeacherId(Integer headTeacherId) { this.headTeacherId = headTeacherId; }
    public String getHeadTeacherName() { return headTeacherName; }
    public void setHeadTeacherName(String headTeacherName) { this.headTeacherName = headTeacherName; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ClassInfo)) return false;
        ClassInfo other = (ClassInfo) o;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id == null ? super.hashCode() : id.hashCode();
    }
}
