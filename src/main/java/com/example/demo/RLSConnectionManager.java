package com.example.demo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.function.Function;

/**
 * Manages PostgreSQL RLS context variables with proper connection scoping.
 * 
 * CRITICAL: This ensures context variables are set and reset on the SAME connection
 * to prevent leaking between concurrent requests when connections are pooled.
 */
@Component
public class RLSConnectionManager {
    
    private final DataSource dataSource;

    public RLSConnectionManager(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Executes an operation with RLS context variables set on a dedicated connection.
     * The connection is obtained, configured, used, reset, and returned to pool - all atomically.
     * 
     * @param userId The user ID to set in the context
     * @param operation The operation to execute (receives JdbcTemplate bound to the connection)
     * @param <T> Return type
     * @return Result of the operation
     */
    public <T> T executeWithRLSContext(Long userId, Function<JdbcTemplate, T> operation) {
        Connection connection = null;
        try {
            // Get a connection from the pool
            connection = dataSource.getConnection();
            
            // CRITICAL: Set connection to manual commit to ensure atomicity
            connection.setAutoCommit(false);
            
            try {
                // Set the RLS context variable on THIS connection using raw Statement
                try (Statement stmt = connection.createStatement()) {
                    stmt.execute("SET LOCAL app.current_user_id = '" + userId + "'");
                    System.out.println("RLS context set for user: " + userId);
                }
                
                // Verify it's set (for debugging)
                try (Statement stmt = connection.createStatement()) {
                    var rs = stmt.executeQuery("SELECT current_setting('app.current_user_id', true)");
                    if (rs.next()) {
                        String value = rs.getString(1);
                        System.out.println("Verified context value: " + value);
                    }
                }
                
                // Create a JdbcTemplate bound to THIS specific connection
                // Use SingleConnectionDataSource to ensure the template uses this exact connection
                SingleConnectionDataSource singleConnectionDataSource = 
                    new SingleConnectionDataSource(connection, true);
                JdbcTemplate scopedTemplate = new JdbcTemplate(singleConnectionDataSource);
                
                // Execute the operation with the scoped template
                T result = operation.apply(scopedTemplate);
                
                // Commit the transaction
                connection.commit();
                
                return result;
                
            } catch (Exception e) {
                // Rollback on error
                connection.rollback();
                throw new RuntimeException("Error executing RLS operation", e);
            } finally {
                // CRITICAL: Reset the context variable before returning connection to pool
                try (Statement stmt = connection.createStatement()) {
                    stmt.execute("RESET app.current_user_id");
                    System.out.println("RLS context reset");
                } catch (Exception e) {
                    System.err.println("Warning: Failed to reset RLS context: " + e.getMessage());
                }
            }
            
        } catch (SQLException e) {
            throw new RuntimeException("Failed to obtain database connection", e);
        } finally {
            // Return connection to pool
            if (connection != null) {
                try {
                    connection.setAutoCommit(true); // Restore default behavior
                    connection.close(); // Returns to pool
                } catch (SQLException e) {
                    System.err.println("Error closing connection: " + e.getMessage());
                }
            }
        }
    }

    /**
     * Alternative approach: Execute raw SQL with RLS context.
     * Useful when you need full control over the SQL.
     */
    public <T> T executeRawSqlWithRLS(Long userId, String sql, Function<JdbcTemplate, T> resultExtractor) {
        return executeWithRLSContext(userId, template -> {
            return resultExtractor.apply(template);
        });
    }
}
