package com.bank.mobileapp.repository;

import com.bank.mobileapp.model.MobileBank;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MobileBankRepo extends JpaRepository<MobileBank,Long> {
    Optional<MobileBank> findByUsername(String s);

    boolean existsByUsername(String username);
}