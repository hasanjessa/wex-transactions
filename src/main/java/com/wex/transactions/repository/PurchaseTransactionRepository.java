package com.wex.transactions.repository;

import com.wex.transactions.entity.PurchaseTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * Data-access layer for {@link PurchaseTransaction}.
 *
 * <p>Spring Data JPA generates all SQL at startup — no boilerplate needed.
 * Additional query methods can be added here using the derived-query naming
 * convention or {@code @Query} for more complex statements.</p>
 */
@Repository
public interface PurchaseTransactionRepository extends JpaRepository<PurchaseTransaction, UUID> {
}
