package com.bank.mobileapp.gateway.dev;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DevTelecomOperatorRepo extends JpaRepository<DevTelecomOperator, String> {

    Optional<DevTelecomOperator> findByNumberPrefix(String numberPrefix);
}