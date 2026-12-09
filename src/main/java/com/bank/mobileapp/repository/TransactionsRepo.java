package com.bank.mobileapp.repository;

import com.bank.mobileapp.model.TransactionStatus;
import com.bank.mobileapp.model.TransactionType;
import com.bank.mobileapp.model.Transactions;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TransactionsRepo extends JpaRepository<Transactions, Long> {

    @Query("""
            select t from Transactions t
            where t.accountNumber = :account
              and t.createdAt >= :from
              and t.createdAt < :to
            """)
    Page<Transactions> search(@Param("account") String account,
                              @Param("from") Instant from,
                              @Param("to") Instant to,
                              Pageable pageable);

    @Query("""
            select t from Transactions t
            where t.accountNumber = :account
              and t.type = :type
              and t.createdAt >= :from
              and t.createdAt < :to
            """)
    Page<Transactions> searchByType(@Param("account") String account,
                                    @Param("type") TransactionType type,
                                    @Param("from") Instant from,
                                    @Param("to") Instant to,
                                    Pageable pageable);

    Optional<Transactions> findByReferenceAndAccountNumber(String reference, String accountNumber);

    // used by the scheduled job to find transfers that are still waiting for an answer
    List<Transactions> findByTypeAndStatusAndCreatedAtBefore(TransactionType type,
                                                             TransactionStatus status,
                                                             Instant before);

    // total outgoing money (amount + fee) since a moment, used for the daily limit
    @Query("""
            select sum(t.amount + t.fee) from Transactions t
            where t.accountNumber = :account
              and t.type in :types
              and t.status in :statuses
              and t.createdAt >= :from
            """)
    BigDecimal sumOutgoing(@Param("account") String account,
                           @Param("types") List<TransactionType> types,
                           @Param("statuses") List<TransactionStatus> statuses,
                           @Param("from") Instant from);
}