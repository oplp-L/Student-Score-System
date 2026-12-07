package com.ssms.model;

/**
 * 用户账号实体（对应 user 表）。
 * 登录成功后其 refNo 用于关联教师/学生详细信息。
 */
public class User {
    public static final String ROLE_ADMIN   = "ADMIN";
    public static final String ROLE_TEACHER = "TEACHER";
    public static final String ROLE_STUDENT = "STUDENT";

    private Integer id;
    private String username;      // 登录名：管理员账号 / 教师工号 / 学生学号
    private String passwordHash;  // SHA-256 摘要
    private String role;          // ADMIN / TEACHER / STUDENT
    private String refNo;         // 关联工号或学号
    private Integer status;       // 1 启用 0 停用
    private String createdAt;     // 创建时间（yyyy-MM-dd HH:mm:ss）

    public User() { }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getRefNo() { return refNo; }
    public void setRefNo(String refNo) { this.refNo = refNo; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    /** 角色的中文显示名 */
    public String getRoleName() {
        switch (role == null ? "" : role) {
            case ROLE_ADMIN:   return "管理员";
            case ROLE_TEACHER: return "教师";
            case ROLE_STUDENT: return "学生";
            default:           return "未知";
        }
    }
}
