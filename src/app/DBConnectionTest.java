
package app;

import util.DBConnection;
import java.sql.Connection;
import java.sql.SQLException;

public class DBConnectionTest {

    public static void main(String[] args) {
        try (Connection connection = DBConnection.getConnection()) {

            if (connection.isValid(5)) {
                System.out.println("PostgreSQL connected successfully!");
            } else {
                System.err.println("Database connection is not valid.");
            }

        } catch (SQLException e) {
            System.err.println("Database connection failed!");
            e.printStackTrace();
        } finally {
            DBConnection.closePool();
            System.out.println("Database connection pool closed.");
        }
    }
}
