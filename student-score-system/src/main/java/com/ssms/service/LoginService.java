package com.ssms.service;

import com.ssms.dao.UserDao;
import com.ssms.model.User;
import com.ssms.util.LogUtil;
import com.ssms.util.SecurityUtil;

import java.sql.SQLException;

/**
 * 登录业务：校验账号、密码（SHA-256 比对）、账号状态，并记录登录日志。
 */
public class LoginService {

    private final UserDao userDao = new UserDao();

    /**
     * 登录校验
     * @param username 登录名（管理员账号/教师工号/学生学号）
     * @param password 明文密码
     * @return 校验消息：null 表示登录成功，否则为失败原因
     */
    public String login(String username, String password) {
        /* 1. 基本输入校验 */
        if (username == null || username.trim().isEmpty()) {
            return "请输入登录名";
        }
        if (password == null || password.isEmpty()) {
            return "请输入密码";
        }
        try {
            /* 2. 查询账号 */
            User user = userDao.findByUsername(username.trim());
            if (user == null) {
                return "账号不存在";
            }
            /* 3. 摘要比对（数据库中只存 SHA-256 摘要，不存明文） */
            if (!SecurityUtil.sha256(password).equals(user.getPasswordHash())) {
                return "密码错误";
            }
            /* 4. 账号状态检查 */
            if (user.getStatus() == null || user.getStatus() != 1) {
                return "账号已停用，请联系管理员";
            }
            LogUtil.log(username, "登录系统", "角色：" + user.getRoleName() + "，登录成功");
            return null;
        } catch (SQLException e) {
            return "数据库连接失败：" + e.getMessage();
        }
    }

    /** 登录成功后取回用户信息（界面据此跳转到对应主界面） */
    public User getUser(String username) throws SQLException {
        return userDao.findByUsername(username);
    }

    /**
     * 修改密码：先校验旧密码，再写入新摘要
     * @return null 成功；否则失败原因
     */
    public String changePassword(String username, String oldPwd, String newPwd, String confirmPwd) {
        if (!newPwd.equals(confirmPwd)) {
            return "两次输入的新密码不一致";
        }
        if (newPwd.length() < 6) {
            return "新密码长度不能少于 6 位";
        }
        try {
            User user = userDao.findByUsername(username);
            if (user == null) return "账号不存在";
            if (!SecurityUtil.sha256(oldPwd).equals(user.getPasswordHash())) {
                return "原密码错误";
            }
            userDao.updatePassword(username, SecurityUtil.sha256(newPwd));
            LogUtil.log(username, "修改密码", "密码修改成功");
            return null;
        } catch (SQLException e) {
            return "数据库操作失败：" + e.getMessage();
        }
    }
}
