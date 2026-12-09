package com.bank.mobileapp.gateway.dev;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DevPhoneLineRepo extends JpaRepository<DevPhoneLine, Long> {

    Optional<DevPhoneLine> findByPhoneNumber(String phoneNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from DevPhoneLine l where l.phoneNumber = :phone")
    Optional<DevPhoneLine> findForUpdate(@Param("phone") String phone);
}