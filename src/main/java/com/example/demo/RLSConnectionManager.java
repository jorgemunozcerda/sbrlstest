package com.example.demo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionDefinition;

import java.util.function.Supplier;

/**
 * Manages PostgreSQL RLS context variables with proper connection scoping.
 * 
 * Uses programmatic transaction management for better performance.
 */
@Component
public class RLSConnectionManager {
    
    private final JdbcTemplate jdbcTemplate;
    private final PlatformTransactionManager transactionManager;

    public RLSConnectionManager(JdbcTemplate jdbcTemplate, PlatformTransactionManager transactionManager) {
        this.jdbcTemplate = jdbcTemplate;
        this.transactionManager = transactionManager;
    }

    /**
     * Executes an operation with RLS context variables set.
     * Uses programmatic transactions for better performance.
     * 
     * @param userId The user ID to set in the context
     * @param operation The operation to execute
     * @param <T> Return type
     * @return Result of the operation
     */
    public <T> T executeWithRLSContext(Long userId, Supplier<T> operation) {
        // Start transaction
        DefaultTransactionDefinition def = new DefaultTransactionDefinition();
        def.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
        TransactionStatus status = transactionManager.getTransaction(def);
        
        try {
            // Set the RLS context variable (uses transaction connection)
            jdbcTemplate.execute("SET LOCAL app.current_user_id = '" + userId + "'");
            
            // Execute the operation
            T result = operation.get();
            
            // Commit transaction (SET LOCAL auto-reverts after commit)
            transactionManager.commit(status);
            
            return result;
            
        } catch (Exception e) {
            // Rollback on error
            transactionManager.rollback(status);
            throw new RuntimeException("Error executing RLS operation", e);
        }
    }
}
