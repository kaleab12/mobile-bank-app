package com.bank.mobileapp.controller;

import com.bank.mobileapp.dto.AirtimeLookupResponse;
import com.bank.mobileapp.dto.AirtimeRequest;
import com.bank.mobileapp.dto.AirtimeResponse;
import com.bank.mobileapp.service.AirtimeService;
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

@RestController
@RequestMapping("/api/account/airtime")
public class AirtimeController {

    private final AirtimeService service;

    public AirtimeController(AirtimeService service) {
        this.service = service;
    }

    @GetMapping("/lookup")
    public AirtimeLookupResponse lookup(@RequestParam String phone) {
        return service.lookup(phone);
    }

    @PostMapping
    public ResponseEntity<AirtimeResponse> buy(Authentication authentication,
                                               @RequestHeader("Idempotency-Key") String idempotencyKey,
                                               @RequestBody AirtimeRequest request) {
        AirtimeResponse response = service.buy(authentication.getName(), idempotencyKey, request);
        HttpStatus status = switch (response.status()) {
            case "SUCCESS" -> HttpStatus.OK;
            case "PENDING" -> HttpStatus.ACCEPTED;      // 202: accepted, not finished yet
            default -> HttpStatus.BAD_GATEWAY;           // 502: the telecom failed, money returned
        };
        return ResponseEntity.status(status).body(response);
    }
}