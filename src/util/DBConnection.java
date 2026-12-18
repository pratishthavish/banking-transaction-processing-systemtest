
package util;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;

import java.sql.Connection;
import java.sql.SQLException;

public class DBConnection {
    private static final String URL = System.getenv().getOrDefault(
            "DB_URL",
            "jdbc:postgresql://localhost:5432/banking_db"
    );
    private static final String USER = "postgres";
    private static final String PASSWORD = System.getenv("DB_PASSWORD");

    private static final HikariDataSource dataSource = createDataSource();

    private static HikariDataSource createDataSource() {
        if (PASSWORD == null || PASSWORD.isBlank()) {
            throw new IllegalStateException("DB_PASSWORD environment variable is not set");
        }

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(URL);
        config.setUsername(USER);
        config.setPassword(PASSWORD);
        config.setDriverClassName("org.postgresql.Driver");

        config.setPoolName("NGBankConnectionPool");
        config.setRegisterMbeans(true);
        config.setMaximumPoolSize(Integer.parseInt(
                System.getenv().getOrDefault("DB_POOL_SIZE", "20")
        ));
        config.setMinimumIdle(Integer.parseInt(
                System.getenv().getOrDefault("DB_MIN_IDLE", "2")
        ));
        config.setConnectionTimeout(30000);
        config.setIdleTimeout(600000);
        config.setMaxLifetime(1800000);

        return new HikariDataSource(config);
    }

    public static Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    public static void closePool() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }

    public static void printPoolStats() {
        HikariPoolMXBean pool = dataSource.getHikariPoolMXBean();

        System.out.println("HikariCP Pool Stats:");
        System.out.println("Active connections: " + pool.getActiveConnections());
        System.out.println("Idle connections: " + pool.getIdleConnections());
        System.out.println("Total connections: " + pool.getTotalConnections());
        System.out.println("Waiting threads: " + pool.getThreadsAwaitingConnection());
    }
}
