# 学生成绩管理系统（SSMS）

基于 **JDK 8 + Swing + JDBC + MySQL 8** 的桌面端成绩管理系统，采用深色"开发者控制台"界面风格。

![登录界面](student-score-system/docs/screenshots/01_login.png)

## 功能概览

系统分三种角色，共 **18 个功能页面**：

| 角色 | 功能 |
|------|------|
| **学生端**（4 页） | 成绩查询（按学期 / 课程 / 考试类型筛选；平时 / 期末 / 总评 / 班级名次 / 绩点；不及格红色高亮）、成绩分析（学期趋势折线图、各科雷达图、柱状图、学期汇总）、我的选课（自主选课 / 退课，已有成绩不可退）、个人成绩单（打印样式，可导出 Excel / 直接打印）；成绩查询页顶部有学业预警卡片（红色预警 / 学业提示 / 状态良好，补考通过后自动消除） |
| **教师端**（4 页 + 录入对话框） | 我的课程、所有课程（本人课程蓝色高亮）、成绩查询（学期 / 课程 / 班级三条件组合）、成绩分析（人数 / 平均分 / 最高分 / 最低分 / 及格率 + 分数段分布 + 班级对比）；成绩录入按选课名单批量录入平时 / 期末两个成绩，总评按课程权重自动计算，逐行校验 + 事务保存 + 变更留痕；补考 / 重修记录、Excel 导入导出 |
| **管理员端**（9 页） | 学生 / 教师 / 课程 / 班级 / 账号管理、操作日志、学业预警名单（可导出）、成绩变更审计、数据总览（统计卡片 + 图表 + 全库备份） |
| **公共** | 统一登录（SHA-256 摘要比对）、停用账号拦截、修改密码、操作日志；DbGuard 启动自检：MySQL 未启动可一键拉起，表结构缺失可一键初始化，异常弹中文修复建议 |

## 技术栈

- **JDK 8**（`--release 8` 编译，向下兼容）
- **Swing** + **FlatLaf 3.4.1** 深色主题
- **JDBC** + **MySQL 8**（连接池为自实现的轻量 MiniPool，用 JDK 动态代理拦截 `close()` 实现归还）
- **JFreeChart 1.5.4**（趋势图 / 雷达图 / 柱状图 / 饼图）
- **Apache POI 5.2.5**（Excel 导入导出）
- **JUnit 5**（49 个用例）

## 目录结构

```
.
├── start.bat                     # 一键启动（使用自带便携工具链）
├── tools/                        # 便携工具链（JDK 8 / MySQL 8 / Maven，可选）
│   ├── my.ini                    # MySQL 配置（无绝对路径，可整体搬移）
│   ├── start-mysql.bat           # 手动启动数据库
│   └── mysql-data/               # 数据库数据目录（随仓库提供的演示数据）
└── student-score-system/
    ├── pom.xml                   # Maven 配置（编译目标 1.8，shade 打包为可执行 jar）
    ├── src/main/java/com/ssms/
    │   ├── Main.java             # 入口：主题 + 全局异常兜底 + 启动预热
    │   ├── model/                # 9 个实体
    │   ├── dao/                  # 8 个 DAO
    │   ├── service/              # 业务层 + Excel 工具
    │   ├── ui/                   # 登录、三端主界面、主题组件
    │   └── util/                 # 连接池、启动自检、安全、图表、日志等
    ├── src/main/resources/
    │   ├── db.properties         # 数据库连接配置
    │   └── sql/schema.sql        # 建库建表（8 张表）+ 确定性种子数据
    ├── src/test/java/            # 49 个 JUnit 用例 + 冒烟测试 + 截图工具
    └── docs/                     # 架构图 / E-R 图 / 运行截图
```

数据库共 **8 张表**：`user`（账号）、`class`（班级）、`student`、`teacher`、`course`、`sc`（选课）、`score`（成绩）、`score_log`（成绩变更审计）。

总评计算公式：`总评 = 平时 × 课程权重 + 期末 × (1 - 课程权重)`，权重存在 `course.regular_ratio`。

## 使用方式

仓库里同时提供了**源码**和**一套便携工具链**（`tools/` 目录），你可以二选一。

### 方式一：直接使用自带的便携工具链（推荐，开箱即用）

`tools/` 里已经放了免安装的 JDK 8、MySQL 8 和 Maven，只在本项目内使用，不写入系统环境。

1. 把整个仓库解压 / 克隆到**纯英文路径**（例如 `D:/student-score-system`）。
   > 便携版 MySQL 在中文路径下会截断启动参数导致无法启动，这是 Windows 下的已知限制。
2. 双击根目录 `start.bat`：首次运行会自动构建，然后启动程序。
3. 首次登录时如果提示"数据库服务尚未启动"，点【是】，程序会自动启动自带的 MySQL 并初始化数据（约 5~20 秒）。
4. 用下面的默认账号登录。

如果端口 3306 被别的 MySQL 占用，程序会自动改用 3307~3316 的空闲端口并在下次启动时复用，无需手动处理。

### 方式二：使用你自己的工具链和数据库

适合已经装好 JDK 8+ / MySQL 8 / Maven 的环境，可以完全忽略 `tools/` 目录。

```bash
# 1. 初始化数据库（会重建 ssms 库并写入种子数据）
mysql -h127.0.0.1 -uroot -p --default-character-set=utf8mb4 \
      < student-score-system/src/main/resources/sql/schema.sql

# 2. 按你的环境修改连接配置
#    student-score-system/src/main/resources/db.properties
#    默认：localhost:3306/ssms，账号 ssms，密码 Ssms@2026

# 3. 构建并运行
cd student-score-system
mvn clean package -DskipTests
java -Dfile.encoding=UTF-8 -jar target/ssms.jar
```

> 用自有数据库时，需要在 MySQL 里先建好 `db.properties` 中配置的账号（默认 `ssms` / `Ssms@2026`），
> 或直接把 `db.properties` 改成你自己的账号密码。

## 默认账号

| 角色 | 登录名 | 密码 |
|------|--------|------|
| 管理员 | `admin` | `admin123` |
| 教师 | `T001` ~ `T004` | `teacher123` |
| 学生 | `2022010101` ~ `2022010206` | `student123` |
| 管理员新建的学生 / 教师 | 学号 / 工号 | `123456`（初始密码） |

种子数据为虚构演示数据：2 个班级、14 名学生、4 名教师、10 门课程、125 条成绩（含补考样例），所有统计演示可直接复现。

## 运行测试

```bash
cd student-score-system
mvn test        # 49 个 JUnit 用例：工具层 9 个 + 业务集成 40 个
```

测试连接真实数据库，会写库的用例均自带数据构造与清理，可重复执行。

另有交互冒烟脚本（覆盖选课 / 退课 / 录入 / 总评 / 拦截 / 统计 / 预警 / 备份），
入口为 `com.ssms.tools.InteractionSmokeTest`，需要数据库处于运行状态。

## 常见问题

| 问题 | 处理 |
|------|------|
| 点登录没反应 / 连不上数据库 | 登录前会自动检测：按提示一键启动 MySQL 或一键初始化表结构 |
| 提示端口 3306 被占用 | 程序会自动改用 3307~3316 的空闲端口，记录在 `tools/runtime-port.txt`；删除该文件可恢复探测 |
| 提示"MySQL 启动失败" | 弹窗会附带 `tools/mysql-run.log` 末尾与针对性建议（数据目录被锁 / 端口占用 / 缺 VC++ 运行库） |
| 项目路径含中文导致启动失败 | 把整个项目移到纯英文路径后重试 |
| `Access denied for user 'ssms'` | 密码应为 `Ssms@2026`（见 `db.properties`），或改用你自己的账号 |
| 中文乱码 | 启动参数加 `-Dfile.encoding=UTF-8`（`start.bat` 已包含） |
| 窗口跑到屏幕外 | 程序会按屏幕可用区域自动限幅居中 |

## 说明

- 系统不写注册表，运行数据都在项目目录内（`tools/mysql-data` 为数据库数据目录，`logs/` 为操作日志）。
- `tools/` 中的 JDK、MySQL、Maven 均为官方免安装压缩版，仅用于本项目的便捷运行；如果你只需要源码，可以忽略该目录。
- 仓库内的学生 / 教师 / 成绩数据均为程序生成的虚构演示数据。

## 许可证

本项目源码采用 [MIT License](LICENSE) 许可，可自由使用、修改、分发，保留版权声明即可。

`tools/` 目录内为第三方免安装工具链，**不属于本项目源码**，遵循各自的原始许可：

| 组件 | 版本 | 许可证 |
|------|------|--------|
| Eclipse Temurin JDK（Adoptium） | 1.8.0_512 | GPLv2 + Classpath Exception |
| MySQL Community Server | 8.0.44 | GPLv2 |
| Apache Maven | 3.9.16 | Apache License 2.0 |

如需在其他项目中复用这些工具，请遵守对应组件的许可条款。
