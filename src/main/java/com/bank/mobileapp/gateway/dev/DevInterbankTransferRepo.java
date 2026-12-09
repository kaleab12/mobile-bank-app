package com.bank.mobileapp.gateway.dev;

import com.bank.mobileapp.gateway.dev.DevInterbankTransfer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DevInterbankTransferRepo extends JpaRepository<DevInterbankTransfer, Long> {

    Optional<DevInterbankTransfer> findByReference(String reference);
}