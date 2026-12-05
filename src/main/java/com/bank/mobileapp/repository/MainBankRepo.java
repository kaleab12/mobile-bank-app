package com.bank.mobileapp.repository;

import com.bank.mobileapp.model.MainBank;
import org.springframework.data.jpa.repository.JpaRepository;


import java.util.Optional;

public interface MainBankRepo extends JpaRepository<MainBank, String> {
    Optional<MainBank> findByUsername(String username);
}