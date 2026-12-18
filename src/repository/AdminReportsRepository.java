
package repository;

import util.DBConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AdminReportsRepository {

    public List<Map<String, Object>> findTopAccounts() {
        String sql = """
            WITH account_transactions AS (
                SELECT source_account_no AS account_no,
                       amount AS transaction_amount,
                       status AS transaction_status
                FROM bank_transaction
                WHERE source_account_no IS NOT NULL
                UNION ALL
                SELECT destination_account_no AS account_no,
                       amount AS transaction_amount,
                       status AS transaction_status
                FROM bank_transaction
                WHERE destination_account_no IS NOT NULL
            )
            SELECT a.account_no,
                   c.name AS customer_name,
                   COUNT(*) AS transaction_count,
                   COALESCE(
                       SUM(t.transaction_amount)
                       FILTER (WHERE t.transaction_status = 'SUCCESS'),
                       0
                   ) AS successful_amount
            FROM account_transactions t
            JOIN account a ON a.account_no = t.account_no
            JOIN customer c ON c.customer_id = a.customer_id
            GROUP BY a.account_no, c.name
            ORDER BY transaction_count DESC
            LIMIT 10
            """;
        return executeQuery(sql, null);
    }

    public List<Map<String, Object>> findFailureReasons() {
        String sql = """
            SELECT
                CASE
                    WHEN reason ILIKE '%Simulated database failure%'
                        THEN 'Withdrawal failure'
                    ELSE reason
                END AS reason,
                COUNT(*) AS count
            FROM transaction_audit
            WHERE outcome IN ('FAILED', 'REJECTED')
            GROUP BY
                CASE
                    WHEN reason ILIKE '%Simulated database failure%'
                        THEN 'Withdrawal failure'
                    ELSE reason
                END
            ORDER BY count DESC
            """;
        return executeQuery(sql, null);
    }

    public List<Map<String, Object>> findAllFailedTransactions() {
        String sql = """
            SELECT
                bt.transaction_id,
                COALESCE(
                    bt.source_account_no,
                    bt.destination_account_no
                ) AS account_number,
                bt.source_account_no,
                bt.destination_account_no,
                bt.transaction_type,
                bt.amount,
                bt.created_at,
                ta.outcome AS status,
                CASE
                    WHEN ta.reason ILIKE '%Simulated database failure%'
                        THEN 'Withdrawal failure'
                    ELSE ta.reason
                END AS reason
            FROM transaction_audit ta
            JOIN bank_transaction bt
                ON bt.transaction_id = ta.transaction_id
            WHERE ta.outcome IN ('FAILED', 'REJECTED')
            ORDER BY ta.created_at DESC, ta.audit_id DESC
            """;
        return executeQuery(sql, null);
    }

    public List<Map<String, Object>> findTransactionsByFailureReason(String reason) {
        String sql = """
            SELECT
                bt.transaction_id,
                COALESCE(
                    bt.source_account_no,
                    bt.destination_account_no
                ) AS account_number,
                bt.source_account_no,
                bt.destination_account_no,
                bt.transaction_type,
                bt.amount,
                bt.created_at,
                ta.outcome AS status,
                CASE
                    WHEN ta.reason ILIKE '%Simulated database failure%'
                        THEN 'Withdrawal failure'
                    ELSE ta.reason
                END AS reason
            FROM transaction_audit ta
            JOIN bank_transaction bt
                ON bt.transaction_id = ta.transaction_id
            WHERE ta.outcome IN ('FAILED', 'REJECTED')
              AND CASE
                    WHEN ta.reason ILIKE '%Simulated database failure%'
                        THEN 'Withdrawal failure'
                    ELSE ta.reason
                  END = ?
            ORDER BY ta.created_at DESC, ta.audit_id DESC
            """;
        return executeQuery(sql, reason);
    }

    public List<Map<String, Object>> findDailyTransactions(
            String type,
            Timestamp beforeTimestamp,
            String beforeId,
            int limit
    ) {
        StringBuilder sql = new StringBuilder("""
            SELECT
                bt.transaction_id,
                bt.created_at AS transaction_timestamp,
                bt.source_account_no,
                bt.destination_account_no,
                bt.transaction_type,
                bt.amount,
                bt.status
            FROM bank_transaction bt
            WHERE bt.status = 'SUCCESS'
            """);

        if (!"ALL".equals(type)) {
            sql.append(" AND bt.transaction_type = ? ");
        }

        if (beforeTimestamp != null && beforeId != null) {
            sql.append("""
                 AND (bt.created_at, bt.transaction_id) < (?, ?)
                """);
        }

        sql.append("""
            ORDER BY bt.created_at DESC, bt.transaction_id DESC
            LIMIT ?
            """);

        List<Map<String, Object>> results = new ArrayList<>();

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {

            int parameterIndex = 1;

            if (!"ALL".equals(type)) {
                statement.setString(parameterIndex++, type);
            }

            if (beforeTimestamp != null && beforeId != null) {
                statement.setTimestamp(parameterIndex++, beforeTimestamp);
                statement.setString(parameterIndex++, beforeId);
            }

            statement.setInt(parameterIndex, limit);

            try (ResultSet resultSet = statement.executeQuery()) {
                int columnCount = resultSet.getMetaData().getColumnCount();

                while (resultSet.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();

                    for (int i = 1; i <= columnCount; i++) {
                        row.put(
                                toCamelCase(resultSet.getMetaData().getColumnLabel(i)),
                                resultSet.getObject(i)
                        );
                    }

                    results.add(row);
                }
            }

        } catch (SQLException e) {
            throw new RuntimeException(
                    "Unable to retrieve individual transactions", e
            );
        }

        return results;
    }

    public List<Map<String, Object>> findAccountsAboveThreshold(int minimum) {
        String sql = """
            WITH account_transactions AS (
                SELECT source_account_no AS account_no
                FROM bank_transaction
                WHERE source_account_no IS NOT NULL
                UNION ALL
                SELECT destination_account_no
                FROM bank_transaction
                WHERE destination_account_no IS NOT NULL
            )
            SELECT a.account_no, c.name AS customer_name,
                   COUNT(*) AS transaction_count
            FROM account_transactions t
            JOIN account a ON a.account_no = t.account_no
            JOIN customer c ON c.customer_id = a.customer_id
            GROUP BY a.account_no, c.name
            HAVING COUNT(*) > ?
            ORDER BY transaction_count DESC
            """;
        return executeQuery(sql, minimum);
    }

    public List<Map<String, Object>> findCustomers() {
        String sql = """
            SELECT
                c.customer_id,
                c.name,
                c.email,
                COUNT(a.account_no) AS account_count,
                COUNT(a.account_no) FILTER (
                    WHERE a.status = 'ACTIVE'
                ) AS active_account_count,
                CASE
                    WHEN COUNT(a.account_no) FILTER (
                        WHERE a.status = 'ACTIVE'
                    ) > 0 THEN 'ACTIVE'
                    ELSE 'INACTIVE'
                END AS status
            FROM customer c
            LEFT JOIN account a ON a.customer_id = c.customer_id
            GROUP BY c.customer_id, c.name, c.email
            ORDER BY c.name
            """;
        return executeQuery(sql, null);
    }

    public List<Map<String, Object>> findCustomerHistory(String email) {
        String sql = """
    SELECT DISTINCT
           bt.transaction_id AS id,
           a.account_no AS account_number,
           bt.transaction_type AS type,
           bt.amount,
           bt.created_at AS timestamp,
           bt.status
    FROM customer c
    JOIN account a ON a.customer_id = c.customer_id
    JOIN bank_transaction bt
      ON bt.source_account_no = a.account_no
      OR bt.destination_account_no = a.account_no
    WHERE LOWER(c.email) = LOWER(?)
    ORDER BY timestamp DESC
    """;
        return executeQuery(sql, email);
    }

    private List<Map<String, Object>> executeQuery(String sql, Object parameter) {
        List<Map<String, Object>> results = new ArrayList<>();

        try (Connection connection = DBConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            if (parameter != null) {
                if (parameter instanceof Integer value) {
                    statement.setInt(1, value);
                } else {
                    statement.setString(1, parameter.toString());
                }
            }

            try (ResultSet resultSet = statement.executeQuery()) {
                int columnCount = resultSet.getMetaData().getColumnCount();

                while (resultSet.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();

                    for (int i = 1; i <= columnCount; i++) {
                        row.put(
                                toCamelCase(resultSet.getMetaData().getColumnLabel(i)),
                                resultSet.getObject(i)
                        );
                    }

                    results.add(row);
                }
            }

        } catch (SQLException e) {
            throw new RuntimeException("Unable to retrieve administrative reports", e);
        }

        return results;
    }

    private String toCamelCase(String column) {
        StringBuilder result = new StringBuilder();
        boolean uppercaseNext = false;

        for (char character : column.toCharArray()) {
            if (character == '_') {
                uppercaseNext = true;
            } else {
                result.append(uppercaseNext
                        ? Character.toUpperCase(character)
                        : character);
                uppercaseNext = false;
            }
        }

        return result.toString();
    }
}
