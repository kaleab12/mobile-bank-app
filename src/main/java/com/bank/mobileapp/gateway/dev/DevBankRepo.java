package com.bank.mobileapp.gateway.dev;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DevBankRepo extends JpaRepository<DevBank, String> {
}