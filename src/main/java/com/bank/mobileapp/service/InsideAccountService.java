package com.bank.mobileapp.service;

import com.bank.mobileapp.dto.AccountInfoResponse;
import com.bank.mobileapp.exception.AccountNotFoundException;
import com.bank.mobileapp.model.MainBank;
import com.bank.mobileapp.model.MobileBank;
import com.bank.mobileapp.repository.MobileBankRepo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InsideAccountService {

    private final MobileBankRepo mobileBankRepo;

    public InsideAccountService(MobileBankRepo mobileBankRepo) {
        this.mobileBankRepo = mobileBankRepo;
    }

    @Transactional(readOnly = true)
    public AccountInfoResponse accountInfo(String username) {
        MobileBank user = mobileBankRepo.findByUsername(username)
                .orElseThrow(() -> new AccountNotFoundException("your account is not found"));
        MainBank account = user.getMainBank();
        return new AccountInfoResponse(user.getUsername(), account.getAccountNumber(), account.getBalance());
    }


}