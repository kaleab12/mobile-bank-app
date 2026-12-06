package com.bank.mobileapp.repository;

import com.bank.mobileapp.model.TransactionType;
import com.bank.mobileapp.model.Transactions;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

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
}