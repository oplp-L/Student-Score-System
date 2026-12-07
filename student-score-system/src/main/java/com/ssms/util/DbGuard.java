package com.ssms.util;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.File;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * 数据库启动自检（v2.2）：
 * <ol>
 *   <li><b>路径检查</b>：项目路径含中文/非 ASCII 字符时给出明确提示（便携版 mysqld 在中文路径下会截断参数）；</li>
 *   <li><b>自动定位</b>：按程序所在位置查找 tools 与 mysql-* 目录，basedir / datadir 在启动时传入，
 *       不再依赖配置文件里的绝对路径——整个项目可复制到任意位置运行；</li>
 *   <li><b>端口避让</b>：默认端口（3306）被其他 MySQL 占用时，自动在 3307~3316 中挑一个空闲端口
 *       启动本项目实例，并同步切换 JDBC 连接地址；实际端口记录在 tools/runtime-port.txt，下次直接复用；</li>
 *   <li><b>结构修复</b>：检查 8 张表是否齐全，缺表时询问是否执行内置 schema.sql 一键重建；</li>
 *   <li><b>可诊断</b>：启动失败时展示 mysql-run.log 末尾内容并给出针对性处理建议。</li>
 * </ol>
 */
public final class DbGuard {

    /** v2.0 的 8 张表 */
    private static final String[] TABLES =
            {"user", "class", "student", "teacher", "course", "sc", "score", "score_log"};

    /** 实际端口的记录文件（相对 tools 目录） */
    private static final String PORT_FILE = "runtime-port.txt";
    /** 端口避让时向后尝试的数量 */
    private static final int PORT_SCAN_COUNT = 10;

    private DbGuard() { }

    /**
     * 确保数据库可用且结构为最新版本（登录前调用，可弹窗引导）。
     * @return true 表示可以继续使用数据库
     */
    public static boolean ensureReady(Component parent) {
        try {
            File tools = findToolsDir();

            /* 1. 路径检查：便携版 mysqld 不支持中文路径 */
            String badPath = nonAsciiRoot(tools);
            if (badPath != null) {
                SwingUtil.error(parent, "项目路径包含中文或特殊字符：\n" + badPath + "\n\n"
                        + "便携版 MySQL 在中文路径下无法启动（启动参数会被截断）。\n"
                        + "请把整个项目文件夹移动到纯英文路径后重试，例如：D:\\student-score-system\n\n"
                        + "注意：如果解压到了中文用户名目录（如 C:\\Users\\张三\\Desktop），也会触发该问题。");
                return false;
            }

            /* 2. 上次避让时记录的端口仍可用则直接复用 */
            if (tryRecordedPort(tools)) {
                return ensureSchema(parent);
            }

            /* 3. 配置端口可用则直接使用 */
            if (pingServer()) {
                DBUtil.setPortOverride(0);
                return ensureSchema(parent);
            }

            /* 4. 启动本项目自带的 MySQL（端口被占用时自动避让） */
            if (!startMysql(parent)) {
                return false;
            }
            return ensureSchema(parent);
        } catch (SQLException e) {
            SwingUtil.error(parent, "数据库访问失败：\n" + rootMessage(e)
                    + "\n\n请确认已执行 sql/schema.sql 初始化数据库。");
            return false;
        } catch (Throwable t) {
            SwingUtil.error(parent, "数据库自检失败：\n" + rootMessage(t));
            return false;
        }
    }

    /** 校验表结构，缺表时引导重建 */
    private static boolean ensureSchema(Component parent) throws SQLException {
        if (schemaOk()) {
            return true;
        }
        boolean exists = databaseExists();
        String msg = exists
                ? "数据库表结构不是最新版本（缺少班级 / 选课 / 成绩审计等表）。\n\n是否立即初始化？\n\n"
                  + "注意：将重建 ssms 数据库并恢复演示数据，已有改动会丢失。"
                : "尚未创建 ssms 数据库。\n\n是否立即初始化？\n\n将自动执行 sql/schema.sql 并写入演示数据。";
        int choice = JOptionPane.showConfirmDialog(parent, msg, "数据库需要初始化",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) {
            return false;
        }
        final Boolean[] result = new Boolean[1];
        final String[] error = new String[1];
        runWithWait(parent, "正在初始化数据库，请稍候……", () -> {
            try {
                initDatabase();
                result[0] = true;
            } catch (Exception e) {
                error[0] = rootMessage(e);
            }
            return true;
        });
        if (result[0] == null) {
            SwingUtil.error(parent, "数据库初始化失败：\n" + error[0]);
            return false;
        }
        SwingUtil.info(parent, "数据库初始化成功，已恢复演示数据。\n\n演示账号：admin / admin123");
        return true;
    }

    // ------------------------------------------------------------------
    // 启动 MySQL
    // ------------------------------------------------------------------

    private static boolean startMysql(Component parent) {
        File tools = findToolsDir();
        File mysqld = tools == null ? null : findMysqld(tools);
        if (mysqld == null) {
            SwingUtil.info(parent, "数据库服务（MySQL）未启动，且未找到项目自带的便携版 MySQL。\n\n"
                    + "请确认项目完整解压（tools 目录内应有 mysql-8.0.* 文件夹），或手动启动数据库后重试。");
            return false;
        }
        int configured = DBUtil.getPort();
        boolean portBusy = isPortOpen(configured);
        String extra = portBusy
                ? "\n检测到端口 " + configured + " 已被其他 MySQL 占用，将自动改用空闲端口启动本项目实例。"
                : "";
        int choice = JOptionPane.showConfirmDialog(parent,
                "数据库服务（MySQL）尚未启动。\n\n是否现在自动启动？" + extra
                        + "\n（启动项目 tools 目录内的便携版 MySQL，不改动系统环境）",
                "数据库未启动", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) {
            return false;
        }
        final boolean[] ok = {false};
        final int[] usedPort = {0};
        runWithWait(parent, "正在启动数据库服务，请稍候……", () -> {
            ok[0] = startDatabaseQuiet(tools, usedPort);
            return ok[0];
        });
        if (!ok[0]) {
            SwingUtil.error(parent, "MySQL 启动失败。\n\n" + diagnose(tools));
            return false;
        }
        if (usedPort[0] != configured) {
            SwingUtil.info(parent, "检测到端口 " + configured + " 被占用，已改用端口 "
                    + usedPort[0] + " 启动本项目数据库。");
        }
        LogUtil.log("SYSTEM", "启动数据库", "便携版 MySQL 启动成功，端口 " + usedPort[0]);
        return true;
    }

    /**
     * 静默启动本项目自带 MySQL（无界面，供自检与自动化测试调用）。
     * @param tools    tools 目录
     * @param usedPort 输出实际使用的端口（长度 ≥1 的数组，可为 null）
     * @return 是否启动成功
     */
    public static boolean startDatabaseQuiet(File tools, int[] usedPort) {
        File mysqld = findMysqld(tools);
        if (mysqld == null) {
            return false;
        }
        File baseDir = mysqld.getParentFile().getParentFile();
        File dataDir = new File(tools, "mysql-data");
        int configured = DBUtil.getPort();
        int port = configured;
        if (isPortOpen(port)) {
            port = findFreePort(configured + 1, PORT_SCAN_COUNT);
            if (port < 0) {
                return false;
            }
        }
        if (usedPort != null && usedPort.length > 0) {
            usedPort[0] = port;
        }
        /* 先切换连接地址，启动完成后 pingServer() 才能连到正确端口 */
        DBUtil.setPortOverride(port == configured ? 0 : port);

        File ini = new File(tools, "my.ini");
        File log = new File(tools, "mysql-run.log");
        ProcessBuilder pb = new ProcessBuilder(
                mysqld.getAbsolutePath(),
                "--defaults-file=" + ini.getAbsolutePath(),
                "--basedir=" + baseDir.getAbsolutePath(),
                "--datadir=" + dataDir.getAbsolutePath(),
                "--port=" + port,
                "--console");
        pb.directory(tools);
        pb.redirectErrorStream(true);
        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(log));
        Process process;
        try {
            process = pb.start();
        } catch (Exception e) {
            return false;
        }
        for (int i = 0; i < 120; i++) {          // 最长等待 60 秒
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
            if (pingServer()) {
                rememberPort(tools, port, configured);
                return true;
            }
            if (!process.isAlive() && i > 3) {
                break;                           // 进程已退出：启动失败
            }
        }
        return false;
    }

    /** 记录实际使用的端口（默认端口则删除记录） */
    private static void rememberPort(File tools, int port, int configured) {
        File f = new File(tools, PORT_FILE);
        try {
            if (port == configured) {
                Files.deleteIfExists(f.toPath());
            } else {
                Files.write(f.toPath(), String.valueOf(port).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignore) {
            // 记录失败只影响下次启动速度，不影响使用
        }
    }

    /** 读取上次记录的非默认端口，若仍可连接则复用 */
    private static boolean tryRecordedPort(File tools) {
        if (tools == null) {
            return false;
        }
        File f = new File(tools, PORT_FILE);
        if (!f.isFile()) {
            return false;
        }
        try {
            int port = Integer.parseInt(new String(Files.readAllBytes(f.toPath()),
                    StandardCharsets.UTF_8).trim());
            if (port <= 0 || port == DBUtil.getPort()) {
                Files.deleteIfExists(f.toPath());
                return false;
            }
            if (!isPortOpen(port)) {
                Files.deleteIfExists(f.toPath());
                DBUtil.setPortOverride(0);
                return false;
            }
            DBUtil.setPortOverride(port);
            if (pingServer()) {
                return true;
            }
            DBUtil.setPortOverride(0);
            Files.deleteIfExists(f.toPath());
            return false;
        } catch (Exception e) {
            try {
                Files.deleteIfExists(f.toPath());
            } catch (Exception ignore) {
                // 删除失败不影响主流程
            }
            DBUtil.setPortOverride(0);
            return false;
        }
    }

    // ------------------------------------------------------------------
    // 诊断信息
    // ------------------------------------------------------------------

    /** 生成失败诊断：路径、数据目录、日志末尾与针对性建议 */
    public static String diagnose(File tools) {
        StringBuilder sb = new StringBuilder();
        sb.append("项目路径：").append(tools == null ? "未找到 tools 目录"
                : tools.getParentFile().getAbsolutePath()).append('\n');
        sb.append("数据目录：").append(tools == null ? "-"
                : new File(tools, "mysql-data").getAbsolutePath()).append('\n');
        sb.append("实际端口：").append(DBUtil.getPort()).append('\n');
        if (tools != null) {
            String tail = readLogTail(new File(tools, "mysql-run.log"), 12);
            if (!tail.isEmpty()) {
                sb.append("\nMySQL 日志（末尾）：\n").append(tail);
            }
            if (tail.contains("Unable to lock") || tail.contains("another mysqld")) {
                sb.append("\n\n原因：数据目录正被另一个 mysqld 进程占用。\n"
                        + "处理：在任务管理器中结束所有 mysqld.exe 后重试。");
            } else if (tail.contains("Failed to set datadir")
                    || tail.contains("Can't create/write")) {
                sb.append("\n\n原因：数据目录不可写或路径异常。\n"
                        + "处理：确认项目路径为纯英文、非只读解压；必要时删除 tools\\mysql-data 后重新初始化。");
            } else if (tail.contains("10048") || tail.contains("bind on TCP/IP")) {
                sb.append("\n\n原因：端口被占用。\n"
                        + "处理：关闭占用端口的程序，或删除 tools\\runtime-port.txt 后重试。");
            } else if (tail.contains("VCRUNTIME") || tail.contains("MSVCP")) {
                sb.append("\n\n原因：系统缺少 Visual C++ 运行库。\n"
                        + "处理：安装 Microsoft Visual C++ 2015-2022 Redistributable (x64) 后重试。");
            }
        }
        return sb.toString();
    }

    /** 读取日志末尾若干行 */
    public static String readLogTail(File log, int lines) {
        if (log == null || !log.isFile()) {
            return "";
        }
        try {
            List<String> all = Files.readAllLines(log.toPath(), StandardCharsets.UTF_8);
            int from = Math.max(0, all.size() - lines);
            return String.join("\n", all.subList(from, all.size()));
        } catch (Exception e) {
            return "（读取日志失败：" + e.getMessage() + "）";
        }
    }

    /** 预热：数据库可用时预先放入一条可用连接，让首次查询不再等待建连。失败时静默忽略。 */
    public static void warmUp() {
        try {
            DBUtil.getConnection().close();
        } catch (Exception ignore) {
            // 预热失败不影响正常流程
        }
    }

    // ------------------------------------------------------------------
    // 探测
    // ------------------------------------------------------------------

    /** 不带库名的连接地址：即使 ssms 库不存在也能连上服务器 */
    public static String serverUrl() {
        String url = DBUtil.getUrl();
        int scheme = url.indexOf("://");
        int hostEnd = url.indexOf('/', scheme + 3);
        int query = url.indexOf('?');
        if (hostEnd < 0 || (query >= 0 && hostEnd > query)) {
            return url;
        }
        String queryPart = query >= 0 ? url.substring(query) : "";
        return url.substring(0, hostEnd) + "/" + queryPart;
    }

    /** 连接地址中的库名 */
    public static String databaseName() {
        String url = DBUtil.getUrl();
        int scheme = url.indexOf("://");
        int hostEnd = url.indexOf('/', scheme + 3);
        if (hostEnd < 0) {
            return "";
        }
        int query = url.indexOf('?', hostEnd);
        return url.substring(hostEnd + 1, query < 0 ? url.length() : query);
    }

    /** 给地址补上连接超时，避免 MySQL 未启动时长时间卡顿 */
    private static String withTimeout(String url) {
        if (url.contains("connectTimeout")) {
            return url;
        }
        return url + (url.contains("?") ? "&" : "?") + "connectTimeout=3000";
    }

    /** MySQL 服务是否可以连接（不依赖具体库） */
    public static boolean pingServer() {
        try (Connection c = DriverManager.getConnection(withTimeout(serverUrl()),
                DBUtil.getUser(), DBUtil.getPassword());
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT 1")) {
            return rs.next();
        } catch (SQLException e) {
            return false;
        }
    }

    /** ssms 库是否存在 */
    public static boolean databaseExists() throws SQLException {
        String sql = "SELECT COUNT(*) FROM information_schema.schemata WHERE schema_name = ?";
        try (Connection c = DriverManager.getConnection(withTimeout(serverUrl()),
                DBUtil.getUser(), DBUtil.getPassword());
             java.sql.PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, databaseName());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    /** 8 张表是否齐全 */
    public static boolean schemaOk() throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name IN (");
        for (int i = 0; i < TABLES.length; i++) {
            sql.append(i == 0 ? "?" : ", ?");
        }
        sql.append(")");
        try (Connection c = DBUtil.getConnection();
             java.sql.PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < TABLES.length; i++) {
                ps.setString(i + 1, TABLES[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) == TABLES.length;
            }
        }
    }

    /** 端口是否有进程在监听 */
    public static boolean isPortOpen(int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), 800);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** 在 [from, from+count) 中找一个可绑定的端口，找不到返回 -1 */
    public static int findFreePort(int from, int count) {
        for (int p = from; p < from + count; p++) {
            if (p > 65535) {
                break;
            }
            try (ServerSocket ss = new ServerSocket()) {
                ss.setReuseAddress(false);
                ss.bind(new InetSocketAddress("127.0.0.1", p));
                return p;
            } catch (Exception ignore) {
                // 被占用，继续尝试下一个
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------
    // 路径定位
    // ------------------------------------------------------------------

    /** 在当前目录及其上级目录中查找项目的 tools 目录（以 my.ini 为标志） */
    public static File findToolsDir() {
        Path cur = Paths.get("").toAbsolutePath();
        for (int up = 0; up <= 5 && cur != null; up++) {
            Path ini = cur.resolve("tools").resolve("my.ini");
            if (Files.exists(ini)) {
                return cur.resolve("tools").toFile();
            }
            cur = cur.getParent();
        }
        return null;
    }

    /** 在 tools 目录下查找 mysqld.exe（兼容不同的 mysql-x.x.xx 目录名） */
    public static File findMysqld(File tools) {
        File[] dirs = tools.listFiles();
        if (dirs == null) {
            return null;
        }
        for (File d : dirs) {
            File exe = new File(d, "bin/mysqld.exe");
            if (exe.isFile()) {
                return exe;
            }
        }
        return null;
    }

    /** 项目路径含非 ASCII 字符时返回该路径，否则返回 null */
    public static String nonAsciiRoot(File tools) {
        if (tools == null) {
            return null;
        }
        String root = tools.getParentFile().getAbsolutePath();
        for (int i = 0; i < root.length(); i++) {
            if (root.charAt(i) > 127) {
                return root;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------
    // 初始化数据库
    // ------------------------------------------------------------------

    /** 执行 sql/schema.sql 重建数据库 */
    public static void initDatabase() throws Exception {
        String sql;
        try (InputStream in = DbGuard.class.getResourceAsStream("/sql/schema.sql")) {
            if (in == null) {
                throw new IllegalStateException("未找到 sql/schema.sql");
            }
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            sql = new String(bos.toByteArray(), StandardCharsets.UTF_8);
        }
        List<String> statements = splitScript(sql);
        try (Connection c = DriverManager.getConnection(withTimeout(serverUrl()),
                DBUtil.getUser(), DBUtil.getPassword());
             Statement st = c.createStatement()) {
            for (String s : statements) {
                st.execute(s);
            }
        }
        LogUtil.log("SYSTEM", "初始化数据库", "执行 schema.sql，共 " + statements.size() + " 条语句");
    }

    /**
     * 把 SQL 脚本拆成单条语句：去掉 -- 注释，按分号切分（忽略字符串字面量中的分号）。
     * @return 非空语句列表
     */
    public static List<String> splitScript(String sql) {
        List<String> out = new ArrayList<>();
        StringBuilder cleaned = new StringBuilder(sql.length());
        for (String line : sql.split("\n")) {
            int c = line.indexOf("--");
            cleaned.append(c >= 0 ? line.substring(0, c) : line).append('\n');
        }
        StringBuilder cur = new StringBuilder();
        boolean inQuote = false;
        for (int i = 0; i < cleaned.length(); i++) {
            char ch = cleaned.charAt(i);
            if (ch == '\'') {
                if (inQuote && i + 1 < cleaned.length() && cleaned.charAt(i + 1) == '\'') {
                    cur.append("''");
                    i++;
                    continue;
                }
                inQuote = !inQuote;
            } else if (ch == ';' && !inQuote) {
                String s = cur.toString().trim();
                if (!s.isEmpty()) {
                    out.add(s);
                }
                cur.setLength(0);
                continue;
            }
            cur.append(ch);
        }
        String tail = cur.toString().trim();
        if (!tail.isEmpty()) {
            out.add(tail);
        }
        return out;
    }

    // ------------------------------------------------------------------
    // 界面辅助
    // ------------------------------------------------------------------

    /**
     * 在后台线程执行耗时任务，同时显示“请稍候”的模态等待框（不阻塞界面绘制）。
     * @return 任务返回值；任务抛异常时返回 false
     */
    private static boolean runWithWait(Component parent, String title, Callable<Boolean> task) {
        final boolean[] result = {false};
        Window owner = SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, title, Dialog.ModalityType.APPLICATION_MODAL);
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBorder(new EmptyBorder(18, 24, 18, 24));
        JLabel label = new JLabel(title);
        JProgressBar bar = new JProgressBar();
        bar.setIndeterminate(true);
        panel.add(label, BorderLayout.NORTH);
        panel.add(bar, BorderLayout.CENTER);
        dialog.setContentPane(panel);
        dialog.setSize(400, 110);
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(parent);

        Thread worker = new Thread(() -> {
            try {
                result[0] = task.call();
            } catch (Exception e) {
                result[0] = false;
            }
            SwingUtilities.invokeLater(dialog::dispose);
        }, "db-guard-worker");
        worker.setDaemon(true);
        worker.start();
        dialog.setVisible(true);
        return result[0];
    }

    /** 提取异常的根因消息 */
    public static String rootMessage(Throwable t) {
        Throwable cur = t;
        while (cur.getCause() != null && cur.getCause() != cur) {
            cur = cur.getCause();
        }
        String m = cur.getMessage();
        return m == null || m.isEmpty() ? cur.toString() : m;
    }
}
