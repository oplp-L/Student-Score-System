package com.ssms.model;

import java.math.BigDecimal;

/** 学生实体（对应 student 表，v2.0：班级外键 + 学籍状态） */
public class Student {
    private Integer id;
    private String studentNo;   // 学号
    private String name;        // 姓名
    private String gender;      // 性别
    private Integer classId;    // 班级 id
    private String status;      // 学籍状态：在读 / 休学 / 退学
    private String phone;       // 联系电话

    /* ---- 联查展示字段 ---- */
    private String className;   // 班级名称（联查 class 表）
    private String major;       // 专业（联查）

    public Student() { }

    public Student(String studentNo, String name, String gender,
                   Integer classId, String status, String phone) {
        this.studentNo = studentNo;
        this.name = name;
        this.gender = gender;
        this.classId = classId;
        this.status = status;
        this.phone = phone;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getStudentNo() { return studentNo; }
    public void setStudentNo(String studentNo) { this.studentNo = studentNo; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public Integer getClassId() { return classId; }
    public void setClassId(Integer classId) { this.classId = classId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getClassName() { return className; }
    public void setClassName(String className) { this.className = className; }
    public String getMajor() { return major; }
    public void setMajor(String major) { this.major = major; }
}
