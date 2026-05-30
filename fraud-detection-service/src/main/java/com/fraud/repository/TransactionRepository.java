package com.fraud.repository;

import com.fraud.entity.TransactionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<TransactionEntity, Long> {

    Optional<TransactionEntity> findByTransactionId(String transactionId);

    boolean existsByTransactionId(String transactionId);

    long countByCreatedAtAfter(Instant since);

    long countByDecisionAndCreatedAtAfter(String decision, Instant since);

    Page<TransactionEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Query("select coalesce(sum(t.amount), 0) from TransactionEntity t " +
            "where t.decision = 'BLOCK' and t.createdAt >= :since")
    BigDecimal sumBlockedAmountSince(@Param("since") Instant since);

    @Query("select t.merchantId as merchantId, count(t) as total, " +
            "sum(case when t.decision = 'BLOCK' then 1 else 0 end) as blocked " +
            "from TransactionEntity t where t.createdAt >= :since " +
            "group by t.merchantId order by blocked desc")
    List<MerchantFraudView> topMerchantsByFraud(@Param("since") Instant since, Pageable pageable);

    @Query(value = """
            select date_trunc('hour', created_at) as bucket,
                   count(*) as total,
                   sum(case when decision = 'BLOCK' then 1 else 0 end) as blocked
            from transactions
            where created_at >= :since
            group by bucket
            order by bucket
            """, nativeQuery = true)
    List<TimeseriesView> fraudRateByHour(@Param("since") Instant since);

    interface MerchantFraudView {
        String getMerchantId();
        long getTotal();
        long getBlocked();
    }

    interface TimeseriesView {
        Instant getBucket();
        long getTotal();
        long getBlocked();
    }
}
