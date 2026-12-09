package com.bank.mobileapp.gateway.dev;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DevAirtimeTopupRepo extends JpaRepository<DevAirtimeTopup, Long> {

    Optional<DevAirtimeTopup> findByReference(String reference);
}