package com.bank.mobileapp.repository;

import com.bank.mobileapp.model.MainBank;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MainBankRepo extends JpaRepository<MainBank, String> {

    Optional<MainBank> findByUsername(String username);

    // select ... for update: a second transfer on the same account waits for this one
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("select m from MainBank m where m.accountNumber = :account")
    Optional<MainBank> findByAccountNumberForUpdate(@Param("account") String account);
}