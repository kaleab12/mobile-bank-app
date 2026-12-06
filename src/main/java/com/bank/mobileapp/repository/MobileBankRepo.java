package com.bank.mobileapp.repository;

import com.bank.mobileapp.model.MobileBank;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MobileBankRepo extends JpaRepository<MobileBank, Long> {

    Optional<MobileBank> findByUsername(String username);

    boolean existsByUsername(String username);

    // only the account number: no stale copy of the balance is loaded before the lock
    @Query("select m.mainBank.accountNumber from MobileBank m where m.username = :username")
    Optional<String> findAccountNumberByUsername(@Param("username") String username);

    // locks the row so two simultaneous wrong passwords cannot both write the same counter
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MobileBank m where m.username = :username")
    Optional<MobileBank> findByUsernameForUpdate(@Param("username") String username);
}