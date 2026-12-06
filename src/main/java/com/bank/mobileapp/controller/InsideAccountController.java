package com.bank.mobileapp.controller;

import com.bank.mobileapp.dto.AccountInfoResponse;
import com.bank.mobileapp.dto.PageResponse;
import com.bank.mobileapp.dto.TransactionResponse;
import com.bank.mobileapp.dto.TransferRequest;
import com.bank.mobileapp.dto.TransferResponse;
import com.bank.mobileapp.service.InsideAccountService;
import com.bank.mobileapp.service.TransactionService;
import com.bank.mobileapp.service.TransferService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/account")
public class InsideAccountController {

    private final InsideAccountService accountService;
    private final TransactionService transactionService;
    private final TransferService transferService;

    public InsideAccountController(InsideAccountService accountService,
                                   TransactionService transactionService,
                                   TransferService transferService) {
        this.accountService = accountService;
        this.transactionService = transactionService;
        this.transferService = transferService;
    }

    @GetMapping("/info")
    public AccountInfoResponse accountInfo(Authentication authentication) {
        return accountService.accountInfo(authentication.getName());
    }

    @GetMapping("/transactions")
    public PageResponse<TransactionResponse> transactions(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        return transactionService.history(authentication.getName(), page, size, type, from, to);
    }

    @PostMapping("/transfer")
    public TransferResponse transfer(Authentication authentication,
                                     @RequestHeader("Idempotency-Key") String idempotencyKey,
                                     @RequestBody TransferRequest request) {
        return transferService.transfer(authentication.getName(), idempotencyKey, request);
    }
}