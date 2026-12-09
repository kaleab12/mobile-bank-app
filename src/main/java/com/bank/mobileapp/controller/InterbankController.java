package com.bank.mobileapp.controller;

import com.bank.mobileapp.dto.InterbankLookupResponse;
import com.bank.mobileapp.dto.InterbankTransferRequest;
import com.bank.mobileapp.dto.InterbankTransferResponse;
import com.bank.mobileapp.gateway.BankInfo;
import com.bank.mobileapp.service.InterbankService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/account/interbank")
public class InterbankController {

    private final InterbankService service;

    public InterbankController(InterbankService service) {
        this.service = service;
    }

    @GetMapping("/banks")
    public List<BankInfo> banks() {
        return service.banks();
    }

    @GetMapping("/lookup")
    public InterbankLookupResponse lookup(@RequestParam String bankCode,
                                          @RequestParam String account) {
        return service.lookup(bankCode, account);
    }

    @PostMapping("/transfer")
    public ResponseEntity<InterbankTransferResponse> transfer(
            Authentication authentication,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestBody InterbankTransferRequest request) {
        InterbankTransferResponse response =
                service.transfer(authentication.getName(), idempotencyKey, request);
        HttpStatus status = switch (response.status()) {
            case "SUCCESS" -> HttpStatus.OK;
            case "PENDING" -> HttpStatus.ACCEPTED;      // 202: accepted, not finished yet
            default -> HttpStatus.BAD_GATEWAY;           // 502: the other bank failed, money returned
        };
        return ResponseEntity.status(status).body(response);
    }
}