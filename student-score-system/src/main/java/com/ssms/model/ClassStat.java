package com.ssms.model;

/**
 * 班级统计信息（人数 / 课程门数 / 平均分 / 最高分 / 最低分），由 class 与 score 表联查分组统计得到。
 */
public class ClassStat {
    private String name;      // 班级名称
    private int students;     // 学生人数
    private int courses;      // 有成绩记录的课程门数
    private double average;   // 平均分
    private double max;       // 最高分
    private double min;       // 最低分

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getStudents() { return students; }
    public void setStudents(int students) { this.students = students; }
    public int getCourses() { return courses; }
    public void setCourses(int courses) { this.courses = courses; }
    public double getAverage() { return average; }
    public void setAverage(double average) { this.average = average; }
    public double getMax() { return max; }
    public void setMax(double max) { this.max = max; }
    public double getMin() { return min; }
    public void setMin(double min) { this.min = min; }
}
