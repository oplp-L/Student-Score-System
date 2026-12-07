package com.ssms.model;

/**
 * 成绩变更审计记录（对应 score_log 表，v2.0 新增）。
 * 教师 / 管理员对成绩的每一次录入、修改、删除都留痕。
 */
public class ScoreLog {
    private Integer id;
    private Integer scoreId;
    private String operator;    // 操作人登录名
    private String action;      // 录入 / 修改 / 删除
    private String oldValue;    // 变更前（平时 / 期末 / 总评）
    private String newValue;    // 变更后（平时 / 期末 / 总评）
    private String changeTime;  // 变更时间

    /* ---- 联查展示字段 ---- */
    private String studentNo;
    private String studentName;
    private String courseName;
    private String term;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Integer getScoreId() { return scoreId; }
    public void setScoreId(Integer scoreId) { this.scoreId = scoreId; }
    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getOldValue() { return oldValue; }
    public void setOldValue(String oldValue) { this.oldValue = oldValue; }
    public String getNewValue() { return newValue; }
    public void setNewValue(String newValue) { this.newValue = newValue; }
    public String getChangeTime() { return changeTime; }
    public void setChangeTime(String changeTime) { this.changeTime = changeTime; }
    public String getStudentNo() { return studentNo; }
    public void setStudentNo(String studentNo) { this.studentNo = studentNo; }
    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }
    public String getCourseName() { return courseName; }
    public void setCourseName(String courseName) { this.courseName = courseName; }
    public String getTerm() { return term; }
    public void setTerm(String term) { this.term = term; }
}
