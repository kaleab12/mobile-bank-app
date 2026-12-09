package com.bank.mobileapp.gateway.dev;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DevBankAccountRepo extends JpaRepository<DevBankAccount, Long> {

    Optional<DevBankAccount> findByBankCodeAndAccountNumber(String bankCode, String accountNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from DevBankAccount a where a.bankCode = :bank and a.accountNumber = :account")
    Optional<DevBankAccount> findForUpdate(@Param("bank") String bank, @Param("account") String account);
}