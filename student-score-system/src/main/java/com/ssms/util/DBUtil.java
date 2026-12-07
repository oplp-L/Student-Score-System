package com.ssms.util;

import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 数据库连接工具类 v2.0：内置轻量级连接池 MiniPool。
 *
 * <p>getConnection() 借出连接，DAO 层依旧用 try-with-resources 调用 close()——
 * close() 被 JDK 动态代理拦截，实际动作是“归还连接池”而不是关闭物理连接，
 * 因此所有 DAO 代码无需改动即完成接入。</p>
 *
 * <p>设计要点：</p>
 * <ul>
 *   <li><b>懒加载</b>：类加载时只读取配置、注册驱动，<b>不连接数据库</b>。
 *       MySQL 未启动时不会抛 ExceptionInInitializerError，而是由 getConnection()
 *       抛出普通 SQLException，界面层可以友好提示；</li>
 *   <li><b>借出前校验</b>：归还的连接再次借出前用 isValid() 检查，失效连接直接丢弃并重建，
 *       数据库重启后无需重启程序；</li>
 *   <li><b>弹性容量</b>：池内空闲连接最多 10 条；池空时先等待 3 秒，仍无空闲则新建连接，
 *       用完归还时池已满就真正关闭；</li>
 *   <li><b>归还复位</b>：归还前恢复 autoCommit = true，防止上一次事务状态污染下一次借出；</li>
 *   <li><b>防误用</b>：已归还的代理连接再被调用会抛出异常，而不是操作到别人的连接。</li>
 * </ul>
 */
public class DBUtil {

    private static String DRIVER;     // 驱动类名
    private static String URL;        // 当前生效的 JDBC 连接地址
    private static String BASE_URL;   // 配置文件中的原始地址（端口覆盖时据此还原）
    private static String USER;       // 数据库用户名
    private static String PASSWORD;   // 数据库密码

    /** 池内最多保留的空闲连接数 */
    private static final int POOL_SIZE = 10;
    /** 池空时的等待时间（秒） */
    private static final long BORROW_TIMEOUT_SECONDS = 3;

    /** 空闲连接队列 */
    private static final BlockingQueue<Connection> POOL = new ArrayBlockingQueue<>(POOL_SIZE);

    /* 静态块：只加载配置并注册驱动，不做任何网络连接 */
    static {
        try (InputStream in = DBUtil.class.getResourceAsStream("/db.properties")) {
            Properties p = new Properties();
            if (in == null) {
                throw new IllegalStateException("未找到 db.properties 配置文件");
            }
            p.load(in);
            DRIVER   = p.getProperty("jdbc.driver");
            BASE_URL = p.getProperty("jdbc.url");
            URL      = BASE_URL;
            USER     = p.getProperty("jdbc.username");
            PASSWORD = p.getProperty("jdbc.password");
            Class.forName(DRIVER);
        } catch (Exception e) {
            throw new ExceptionInInitializerError("读取数据库配置失败：" + e.getMessage());
        }
    }

    private DBUtil() { }

    /** 新建一条物理连接（MySQL 未启动时在这里抛出 SQLException） */
    private static Connection createPhysical() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    /**
     * 借出一条连接：优先复用池内空闲连接，池空则等待后新建。
     * @return 代理连接，调用 close() 即归还
     * @throws SQLException 数据库未启动、账号错误等
     */
    public static Connection getConnection() throws SQLException {
        Connection raw = null;
        try {
            raw = POOL.poll(BORROW_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (raw != null) {
            if (isValid(raw)) {
                return wrap(raw);
            }
            closeQuietly(raw);          // 失效连接（如数据库重启过）：丢弃重建
        }
        return wrap(createPhysical());
    }

    /**
     * 探测数据库服务是否可用（SELECT 1），不占用连接池。
     * @return true 表示可连接
     */
    public static boolean ping() {
        try (Connection c = createPhysical();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT 1")) {
            return rs.next();
        } catch (SQLException e) {
            return false;
        }
    }

    /** 连接地址（启动自检时用于判断“服务未启动”还是“数据库不存在”） */
    public static String getUrl() {
        return URL;
    }

    /** 解析当前地址中的端口，例如 3306 */
    public static int getPort() {
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("//[^/:]+:(\\d+)/").matcher(URL);
        return m.find() ? Integer.parseInt(m.group(1)) : 3306;
    }

    /**
     * 覆盖连接端口（启动自检发现 3306 被其他 MySQL 占用时，
     * 会在其他端口启动本项目自带的实例并调用此方法切换）。
     * @param port 实际可用端口；传 0 恢复配置文件中的原始端口
     */
    public static void setPortOverride(int port) {
        if (port <= 0) {
            URL = BASE_URL;
            return;
        }
        URL = BASE_URL.replaceFirst("//([^/:]+):\\d+/", "//$1:" + port + "/");
    }

    public static String getUser() {
        return USER;
    }

    public static String getPassword() {
        return PASSWORD;
    }

    /** 判断连接是否仍然有效 */
    private static boolean isValid(Connection c) {
        try {
            return c.isValid(1);
        } catch (SQLException e) {
            return false;
        }
    }

    private static void closeQuietly(Connection c) {
        try {
            c.close();
        } catch (SQLException ignore) {
            // 关闭失效连接失败可忽略
        }
    }

    /**
     * 用 JDK 动态代理包装物理连接：拦截 close() 实现归还。
     * 其余方法原样委托给真实连接。
     */
    private static Connection wrap(final Connection real) {
        final AtomicBoolean closed = new AtomicBoolean(false);
        return (Connection) Proxy.newProxyInstance(
                DBUtil.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if ("close".equals(method.getName()) && method.getParameterCount() == 0) {
                        if (!closed.compareAndSet(false, true)) {
                            return null;            // 重复 close 直接忽略
                        }
                        boolean reusable = true;
                        try {
                            if (!real.getAutoCommit()) {
                                real.setAutoCommit(true);   // 复位事务状态
                            }
                            reusable = isValid(real);
                        } catch (SQLException e) {
                            reusable = false;
                        }
                        if (reusable && POOL.offer(real)) {
                            return null;            // 归还成功
                        }
                        closeQuietly(real);         // 池满或已失效：真正关闭
                        return null;
                    }
                    if (closed.get()) {
                        throw new SQLException("连接已归还连接池，请重新获取连接");
                    }
                    try {
                        return method.invoke(real, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }
}
