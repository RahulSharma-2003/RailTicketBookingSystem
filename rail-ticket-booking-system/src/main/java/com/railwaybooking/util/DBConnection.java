package com.railwaybooking.util;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.io.InputStream;
import java.util.Properties;

/**
 * DBConnection - Loads DB configuration in the following priority order:
 *
 *   1. db.properties (src/main/resources/db.properties)
 *   2. Environment variables (DB_URL, DB_USER, DB_PASS)
 *   3. Hardcoded defaults for local development
 *
 * Provides a single global HikariCP DataSource for the application.
 */
public class DBConnection {

    private static final Logger logger = LoggerFactory.getLogger(DBConnection.class);
    private static final HikariDataSource dataSource;

    static {
        HikariConfig config = new HikariConfig();
        Properties props = new Properties();

        try {
            // ----------------------------------------------
            // 1️⃣ Load db.properties from classpath (if exists)
            // ----------------------------------------------
            InputStream in = DBConnection.class.getClassLoader()
                    .getResourceAsStream("db.properties");

            if (in != null) {
                props.load(in);
                logger.info("Loaded DB configuration from db.properties");
            } else {
                logger.warn("db.properties not found. Falling back to environment variables or defaults.");
            }
        } catch (Exception ex) {
            logger.error("Failed to load db.properties. Using fallback configuration.", ex);
        }

        // ----------------------------------------------
        // 2️⃣ Override using ENV variables if present
        // ----------------------------------------------
        String envUrl = System.getenv("DB_URL");
        String envUser = System.getenv("DB_USER");
        String envPass = System.getenv("DB_PASS");

        if (envUrl != null) props.setProperty("db.url", envUrl);
        if (envUser != null) props.setProperty("db.username", envUser);
        if (envPass != null) props.setProperty("db.password", envPass);

        // ----------------------------------------------
        // 3️⃣ Apply defaults if NONE provided
        // ----------------------------------------------
        String url = props.getProperty("db.url",
                "jdbc:mysql://localhost:3306/railway_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
        String user = props.getProperty("db.username", "root");
        String pass = props.getProperty("db.password", "");

        // ----------------------------------------------
        // Configure HikariCP
        // ----------------------------------------------
        config.setJdbcUrl(url);
        config.setUsername(user);
        config.setPassword(pass);
        config.setDriverClassName("com.mysql.cj.jdbc.Driver");

        // Pool settings
        config.setMaximumPoolSize(
                Integer.parseInt(props.getProperty("db.pool.maxPoolSize", "10")));
        config.setMinimumIdle(
                Integer.parseInt(props.getProperty("db.pool.minIdle", "2")));
        config.setIdleTimeout(
                Long.parseLong(props.getProperty("db.pool.idleTimeout", "30000")));
        config.setMaxLifetime(
                Long.parseLong(props.getProperty("db.pool.maxLifetime", "1800000")));
        config.setConnectionTimeout(
                Long.parseLong(props.getProperty("db.pool.connectionTimeout", "30000")));
        config.setConnectionTestQuery(
                props.getProperty("db.pool.connectionTestQuery", "SELECT 1"));
        config.setPoolName(
                props.getProperty("db.pool.name", "RailwayHikariPool"));

        logger.info("Initializing HikariCP with URL: {}", url);

        dataSource = new HikariDataSource(config);

        logger.info("HikariCP Connection Pool initialized successfully.");
    }

    /**
     * Provides the global DataSource.
     */
    public static DataSource getDataSource() {
        return dataSource;
    }

    /**
     * Optional: Close the pool manually (usually handled by server shutdown).
     */
    public static void close() {
        if (dataSource != null) {
            logger.info("Shutting down HikariCP Connection Pool...");
            dataSource.close();
        }
    }
}
