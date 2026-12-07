package com.ssms.model;

/** 教师实体（对应 teacher 表） */
public class Teacher {
    private Integer id;
    private String teacherNo;  // 工号
    private String name;       // 姓名
    private String gender;     // 性别
    private String title;      // 职称
    private String phone;      // 联系电话

    public Teacher() { }

    public Teacher(String teacherNo, String name, String gender, String title, String phone) {
        this.teacherNo = teacherNo;
        this.name = name;
        this.gender = gender;
        this.title = title;
        this.phone = phone;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getTeacherNo() { return teacherNo; }
    public void setTeacherNo(String teacherNo) { this.teacherNo = teacherNo; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
}
