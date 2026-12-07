-- =====================================================================
-- 学生成绩管理系统 v2.0 数据库脚本（MySQL 8.0）
-- 数据库名：ssms   共 8 张表：
--   user / class / student / teacher / course / sc(选课) / score / score_log
--   （user + 6 张业务表；成绩 = 平时 × 权重 + 期末 × (1-权重) → 总评）
-- =====================================================================

DROP DATABASE IF EXISTS ssms;
CREATE DATABASE ssms DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE ssms;

-- ---------------------------------------------------------------------
-- 1. 用户账号表 user（管理员 / 教师 / 学生三类角色共用）
-- ---------------------------------------------------------------------
CREATE TABLE `user` (
  `id`            INT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  `username`      VARCHAR(30)  NOT NULL UNIQUE COMMENT '登录名（管理员 / 工号 / 学号）',
  `password_hash` CHAR(64)     NOT NULL COMMENT 'SHA-256 摘要',
  `role`          VARCHAR(10)  NOT NULL COMMENT '角色：ADMIN/TEACHER/STUDENT',
  `ref_no`        VARCHAR(20)  DEFAULT NULL COMMENT '关联工号或学号',
  `status`        TINYINT      NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
  `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  CONSTRAINT `chk_user_role` CHECK (`role` IN ('ADMIN','TEACHER','STUDENT'))
) ENGINE=InnoDB COMMENT='用户账号表';

-- ---------------------------------------------------------------------
-- 2. 教师表 teacher
-- ---------------------------------------------------------------------
CREATE TABLE `teacher` (
  `id`         INT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  `teacher_no` VARCHAR(20) NOT NULL UNIQUE COMMENT '工号',
  `name`       VARCHAR(30) NOT NULL COMMENT '姓名',
  `gender`     VARCHAR(2)  NOT NULL DEFAULT '男' COMMENT '性别',
  `title`      VARCHAR(30) DEFAULT NULL COMMENT '职称',
  `phone`      VARCHAR(20) DEFAULT NULL COMMENT '联系电话'
) ENGINE=InnoDB COMMENT='教师信息表';

-- ---------------------------------------------------------------------
-- 3. 班级表 class（v2.0 新增：班级实体化，含年级 / 专业 / 班主任）
-- ---------------------------------------------------------------------
CREATE TABLE `class` (
  `id`           INT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  `name`         VARCHAR(30) NOT NULL UNIQUE COMMENT '班级名称',
  `grade`        VARCHAR(10) NOT NULL COMMENT '年级，如 2022 级',
  `major`        VARCHAR(30) NOT NULL COMMENT '专业',
  `head_teacher` INT         DEFAULT NULL COMMENT '班主任 id',
  CONSTRAINT `fk_class_teacher` FOREIGN KEY (`head_teacher`) REFERENCES `teacher`(`id`)
) ENGINE=InnoDB COMMENT='班级表';

-- ---------------------------------------------------------------------
-- 4. 学生表 student（v2.0：班级改为外键，新增学籍状态）
-- ---------------------------------------------------------------------
CREATE TABLE `student` (
  `id`         INT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  `student_no` VARCHAR(20) NOT NULL UNIQUE COMMENT '学号',
  `name`       VARCHAR(30) NOT NULL COMMENT '姓名',
  `gender`     VARCHAR(2)  NOT NULL DEFAULT '男' COMMENT '性别',
  `class_id`   INT         NOT NULL COMMENT '班级 id',
  `status`     VARCHAR(10) NOT NULL DEFAULT '在读' COMMENT '学籍状态：在读/休学/退学',
  `phone`      VARCHAR(20) DEFAULT NULL COMMENT '联系电话',
  CONSTRAINT `fk_student_class` FOREIGN KEY (`class_id`) REFERENCES `class`(`id`),
  CONSTRAINT `chk_student_status` CHECK (`status` IN ('在读','休学','退学')),
  INDEX `idx_student_class` (`class_id`)
) ENGINE=InnoDB COMMENT='学生信息表';

-- ---------------------------------------------------------------------
-- 5. 课程表 course（v2.0：新增课程性质 / 学时 / 平时成绩权重）
-- ---------------------------------------------------------------------
CREATE TABLE `course` (
  `id`            INT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  `course_no`     VARCHAR(20)   NOT NULL UNIQUE COMMENT '课程编号',
  `name`          VARCHAR(50)   NOT NULL COMMENT '课程名称',
  `credit`        DECIMAL(3,1)  NOT NULL DEFAULT 2.0 COMMENT '学分',
  `hours`         INT           NOT NULL DEFAULT 32 COMMENT '学时',
  `type`          VARCHAR(10)   NOT NULL DEFAULT '必修' COMMENT '课程性质：必修/选修',
  `regular_ratio` DECIMAL(3,2)  NOT NULL DEFAULT 0.30 COMMENT '平时成绩权重（0-1）',
  `term`          VARCHAR(15)   NOT NULL COMMENT '开课学期，如 2025-2026-1',
  `teacher_id`    INT           DEFAULT NULL COMMENT '任课教师 id',
  CONSTRAINT `fk_course_teacher` FOREIGN KEY (`teacher_id`) REFERENCES `teacher`(`id`),
  CONSTRAINT `chk_course_ratio` CHECK (`regular_ratio` BETWEEN 0 AND 1),
  INDEX `idx_course_term` (`term`)
) ENGINE=InnoDB COMMENT='课程信息表';

-- ---------------------------------------------------------------------
-- 6. 选课表 sc（v2.0 新增：学生自主选课，成绩资格由选课产生）
-- ---------------------------------------------------------------------
CREATE TABLE `sc` (
  `id`          INT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  `student_id`  INT      NOT NULL COMMENT '学生 id',
  `course_id`   INT      NOT NULL COMMENT '课程 id',
  `term`        VARCHAR(15) NOT NULL COMMENT '选课学期',
  `selected_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '选课时间',
  CONSTRAINT `fk_sc_student` FOREIGN KEY (`student_id`) REFERENCES `student`(`id`),
  CONSTRAINT `fk_sc_course`  FOREIGN KEY (`course_id`)  REFERENCES `course`(`id`),
  CONSTRAINT `uk_sc` UNIQUE (`student_id`, `course_id`, `term`),
  INDEX `idx_sc_course` (`course_id`, `term`)
) ENGINE=InnoDB COMMENT='选课表';

-- ---------------------------------------------------------------------
-- 7. 成绩表 score（v2.0：平时 / 期末 / 总评，考试类型，联合唯一含考试类型）
-- ---------------------------------------------------------------------
CREATE TABLE `score` (
  `id`         INT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  `student_id` INT          NOT NULL COMMENT '学生 id',
  `course_id`  INT          NOT NULL COMMENT '课程 id',
  `term`       VARCHAR(15)  NOT NULL COMMENT '成绩所属学期',
  `exam_type`  VARCHAR(10)  NOT NULL DEFAULT '期末' COMMENT '考试类型：期末/补考/重修',
  `regular`    DECIMAL(5,1) DEFAULT NULL COMMENT '平时成绩 0-100',
  `final`      DECIMAL(5,1) DEFAULT NULL COMMENT '期末成绩 0-100',
  `total`      DECIMAL(5,1) DEFAULT NULL COMMENT '总评成绩（自动计算）',
  `updated_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  CONSTRAINT `fk_score_student` FOREIGN KEY (`student_id`) REFERENCES `student`(`id`),
  CONSTRAINT `fk_score_course`  FOREIGN KEY (`course_id`)  REFERENCES `course`(`id`),
  CONSTRAINT `uk_score` UNIQUE (`student_id`, `course_id`, `term`, `exam_type`)
) ENGINE=InnoDB COMMENT='成绩表';

-- ---------------------------------------------------------------------
-- 8. 成绩变更审计表 score_log（v2.0 新增：修改 / 删除留痕）
-- ---------------------------------------------------------------------
CREATE TABLE `score_log` (
  `id`           INT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
  `score_id`     INT         NOT NULL COMMENT '成绩记录 id',
  `operator`     VARCHAR(30) NOT NULL COMMENT '操作人登录名',
  `action`       VARCHAR(10) NOT NULL COMMENT '动作：录入/修改/删除',
  `student_no`   VARCHAR(20) NOT NULL COMMENT '学号快照（成绩删除后审计仍可读）',
  `student_name` VARCHAR(30) NOT NULL COMMENT '姓名快照',
  `course_name`  VARCHAR(50) NOT NULL COMMENT '课程快照',
  `term`         VARCHAR(15) NOT NULL COMMENT '学期快照',
  `old_value`    VARCHAR(150) DEFAULT NULL COMMENT '变更前（平时/期末/总评）',
  `new_value`    VARCHAR(150) DEFAULT NULL COMMENT '变更后（平时/期末/总评）',
  `change_time`  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '变更时间',
  INDEX `idx_log_score` (`score_id`)
) ENGINE=InnoDB COMMENT='成绩变更审计表';

-- ---------------------------------------------------------------------
-- 种子数据（确定性公式生成，演示与测试数据可完全复现）
-- ---------------------------------------------------------------------
-- 教师与账号
INSERT INTO teacher(teacher_no,name,gender,title,phone) VALUES
('T001','李明','男','教授','13800000101'),
('T002','张华','女','副教授','13800000102'),
('T003','王强','男','讲师','13800000103'),
('T004','刘敏','女','讲师','13800000104');

INSERT INTO user(username,password_hash,role,ref_no) VALUES
('admin', SHA2('admin123',256), 'ADMIN', NULL),
('T001',  SHA2('teacher123',256), 'TEACHER','T001'),
('T002',  SHA2('teacher123',256), 'TEACHER','T002'),
('T003',  SHA2('teacher123',256), 'TEACHER','T003'),
('T004',  SHA2('teacher123',256), 'TEACHER','T004');

-- 班级（班主任由教师担任）
INSERT INTO class(name,grade,major,head_teacher) VALUES
('信管2201','2022级','信息管理与信息系统',1),
('信管2202','2022级','信息管理与信息系统',2);

-- 学生（信管2201 8 人，信管2202 6 人）
INSERT INTO student(student_no,name,gender,class_id,status,phone) VALUES
('2022010101','陈晨','男',1,'在读','13900000101'),
('2022010102','林小雅','女',1,'在读','13900000102'),
('2022010103','赵磊','男',1,'在读','13900000103'),
('2022010104','孙悦','女',1,'在读','13900000104'),
('2022010105','周凯','男',1,'休学','13900000105'),
('2022010106','吴静','女',1,'在读','13900000106'),
('2022010107','郑浩','男',1,'在读','13900000107'),
('2022010108','冯婷','女',1,'在读','13900000108'),
('2022010201','许文博','男',2,'在读','13900000201'),
('2022010202','何雨欣','女',2,'在读','13900000202'),
('2022010203','罗俊杰','男',2,'在读','13900000203'),
('2022010204','高梦琪','女',2,'在读','13900000204'),
('2022010205','梁伟','男',2,'在读','13900000205'),
('2022010206','宋佳琪','女',2,'在读','13900000206');

INSERT INTO user(username,password_hash,role,ref_no)
SELECT student_no, SHA2('student123',256), 'STUDENT', student_no FROM student;

-- 课程（2025-2026-1 六门：必修/选修混合、权重 0.3 或 0.5；上学年四门）
INSERT INTO course(course_no,name,credit,hours,type,regular_ratio,term,teacher_id) VALUES
('C001','Java语言程序设计',4.0,64,'必修',0.30,'2025-2026-1',1),
('C002','数据库原理',3.5,56,'必修',0.30,'2025-2026-1',2),
('C003','数据结构',4.0,64,'必修',0.40,'2025-2026-1',3),
('C004','管理信息系统',2.5,40,'必修',0.30,'2025-2026-1',1),
('C005','高等数学',5.0,80,'必修',0.50,'2025-2026-1',4),
('C006','大学英语',3.0,48,'选修',0.30,'2025-2026-1',2),
('C101','程序设计基础',3.0,48,'必修',0.30,'2024-2025-2',3),
('C102','线性代数',3.0,48,'必修',0.40,'2024-2025-2',4),
('C103','计算机导论',2.0,32,'选修',0.30,'2024-2025-2',1),
('C104','经济学原理',2.5,40,'选修',0.30,'2024-2025-2',2);

-- 选课：2024-2025-2 全员全选；2025-2026-1 按 (学生id×3+课程id) % 6 <> 0 全选
--       除 (学生id+课程id) % 5 = 0 的组合（制造选课差异）
INSERT INTO sc(student_id,course_id,term)
SELECT s.id, c.id, c.term FROM student s
JOIN course c ON c.term = '2024-2025-2';

INSERT INTO sc(student_id,course_id,term)
SELECT s.id, c.id, c.term FROM student s
JOIN course c ON c.term = '2025-2026-1'
WHERE (s.id + c.id) % 5 <> 0;

-- 成绩：2024-2025-2（上学年，全部已录入）
--   平时 = 60 + ((sid*3 + cid*7) mod 31)     → 60~90
--   期末 = 55 + ((sid*5 + cid*13) mod 36)    → 55~90
--   总评 = 平时×权重 + 期末×(1-权重)，保留 1 位
INSERT INTO score(student_id,course_id,term,exam_type,regular,`final`,total)
SELECT sc.student_id, sc.course_id, sc.term, '期末',
       60 + ((sc.student_id*3 + sc.course_id*7) MOD 31),
       55 + ((sc.student_id*5 + sc.course_id*13) MOD 36),
       ROUND((60 + ((sc.student_id*3 + sc.course_id*7) MOD 31)) * c.regular_ratio
           + (55 + ((sc.student_id*5 + sc.course_id*13) MOD 36)) * (1 - c.regular_ratio), 1)
FROM sc
JOIN course c ON c.id = sc.course_id
WHERE sc.term = '2024-2025-2';

-- 成绩：2025-2026-1（本学期，选了课的都有成绩）
INSERT INTO score(student_id,course_id,term,exam_type,regular,`final`,total)
SELECT sc.student_id, sc.course_id, sc.term, '期末',
       55 + ((sc.student_id*7 + sc.course_id*11) MOD 38),
       50 + ((sc.student_id*11 + sc.course_id*17) MOD 41),
       ROUND((55 + ((sc.student_id*7 + sc.course_id*11) MOD 38)) * c.regular_ratio
           + (50 + ((sc.student_id*11 + sc.course_id*17) MOD 41)) * (1 - c.regular_ratio), 1)
FROM sc
JOIN course c ON c.id = sc.course_id
WHERE sc.term = '2025-2026-1';

-- 典型样例：优秀 / 不及格 / 补考（覆盖原期末行旁边追加补考类型行）
UPDATE score SET regular = 92, `final` = 94, total = 93.4
WHERE student_id = 1 AND exam_type = '期末' AND term = '2025-2026-1'
  AND course_id = (SELECT id FROM course WHERE course_no = 'C001');
UPDATE score SET regular = 40, `final` = 38, total = 39.0
WHERE student_id = 3 AND exam_type = '期末' AND term = '2025-2026-1'
  AND course_id = (SELECT id FROM course WHERE course_no = 'C005');
UPDATE score SET regular = 45, `final` = 52, total = 49.2
WHERE student_id = 3 AND exam_type = '期末' AND term = '2025-2026-1'
  AND course_id = (SELECT id FROM course WHERE course_no = 'C003');
UPDATE score SET regular = 50, `final` = 46, total = 47.2
WHERE student_id = 12 AND exam_type = '期末' AND term = '2025-2026-1'
  AND course_id = (SELECT id FROM course WHERE course_no = 'C001');
UPDATE score SET regular = 58, `final` = 55, total = 56.2
WHERE student_id = 12 AND exam_type = '期末' AND term = '2025-2026-1'
  AND course_id = (SELECT id FROM course WHERE course_no = 'C003');
UPDATE score SET regular = 45, `final` = 44, total = 44.3
WHERE student_id = 3 AND exam_type = '期末' AND term = '2025-2026-1'
  AND course_id = (SELECT id FROM course WHERE course_no = 'C006');

-- 补考样例：赵磊高等数学补考通过（总评 68.5），罗俊杰 Java 补考未过（总评 54.9）
INSERT INTO score(student_id,course_id,term,exam_type,regular,`final`,total)
SELECT s.id, c.id, '2025-2026-1', '补考', 70, 67, 68.5
FROM student s JOIN course c ON c.course_no = 'C005' WHERE s.student_no = '2022010103';
INSERT INTO score(student_id,course_id,term,exam_type,regular,`final`,total)
SELECT s.id, c.id, '2025-2026-1', '补考', 50, 57, 54.9
FROM student s JOIN course c ON c.course_no = 'C001' WHERE s.student_no = '2022010203';
