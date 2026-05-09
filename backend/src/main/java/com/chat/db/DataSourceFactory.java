package com.chat.db;

import com.alibaba.druid.pool.DruidDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Druid数据源工厂
 * 单例模式管理数据库连接池
 */
public class DataSourceFactory {
    
    private static final Logger logger = LoggerFactory.getLogger(DataSourceFactory.class);
    private static volatile DruidDataSource dataSource;
    private static final Object lock = new Object();
    
    private DataSourceFactory() {}
    
    /**
     * 获取数据源实例
     * @return DruidDataSource实例
     */
    public static DataSource getDataSource() {
        if (dataSource == null) {
            synchronized (lock) {
                if (dataSource == null) {
                    dataSource = createDataSource();
                }
            }
        }
        return dataSource;
    }
    
    /**
     * 获取数据库连接
     * @return 数据库连接
     * @throws SQLException 获取连接失败时抛出
     */
    public static Connection getConnection() throws SQLException {
        return getDataSource().getConnection();
    }
    
    /**
     * 创建并配置数据源
     */
    private static DruidDataSource createDataSource() {
        Properties props = loadProperties();
        DruidDataSource ds = new DruidDataSource();
        
        // 从环境变量或配置文件获取数据库配置
        String dbHost = System.getenv("DB_HOST");
        String dbPort = System.getenv("DB_PORT");
        String dbUser = System.getenv("DB_USER");
        String dbPassword = System.getenv("DB_PASSWORD");
        
        String url;
        if (dbHost != null && !dbHost.isEmpty()) {
            url = String.format("jdbc:mysql://%s:%s/nio_chat?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true",
                    dbHost, dbPort != null ? dbPort : "3306");
        } else {
            url = props.getProperty("jdbc.url");
        }
        
        ds.setDriverClassName(props.getProperty("jdbc.driverClassName"));
        ds.setUrl(url);
        ds.setUsername(dbUser != null ? dbUser : props.getProperty("jdbc.username"));
        ds.setPassword(dbPassword != null ? dbPassword : props.getProperty("jdbc.password"));
        
        // Druid连接池配置
        ds.setInitialSize(Integer.parseInt(props.getProperty("druid.initialSize", "5")));
        ds.setMaxActive(Integer.parseInt(props.getProperty("druid.maxActive", "20")));
        ds.setMinIdle(Integer.parseInt(props.getProperty("druid.minIdle", "10")));
        ds.setMaxWait(Long.parseLong(props.getProperty("druid.maxWait", "60000")));
        ds.setTimeBetweenEvictionRunsMillis(Long.parseLong(props.getProperty("druid.timeBetweenEvictionRunsMillis", "60000")));
        ds.setMinEvictableIdleTimeMillis(Long.parseLong(props.getProperty("druid.minEvictableIdleTimeMillis", "300000")));
        ds.setValidationQuery(props.getProperty("druid.validationQuery", "SELECT 1"));
        ds.setTestWhileIdle(Boolean.parseBoolean(props.getProperty("druid.testWhileIdle", "true")));
        ds.setTestOnBorrow(Boolean.parseBoolean(props.getProperty("druid.testOnBorrow", "false")));
        ds.setTestOnReturn(Boolean.parseBoolean(props.getProperty("druid.testOnReturn", "false")));
        
        logger.info("Druid DataSource initialized successfully, URL: {}", url);
        return ds;
    }
    
    /**
     * 加载配置文件
     */
    private static Properties loadProperties() {
        Properties props = new Properties();
        try (InputStream is = DataSourceFactory.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (is != null) {
                props.load(is);
            } else {
                logger.warn("db.properties not found, using default values");
            }
        } catch (IOException e) {
            logger.error("Failed to load db.properties", e);
        }
        return props;
    }
    
    /**
     * 关闭数据源
     */
    public static void close() {
        if (dataSource != null) {
            dataSource.close();
            logger.info("Druid DataSource closed");
        }
    }
}
