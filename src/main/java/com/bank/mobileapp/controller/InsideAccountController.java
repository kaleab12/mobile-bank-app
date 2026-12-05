package com.bank.mobileapp.controller;


import com.bank.mobileapp.dto.*;
import com.bank.mobileapp.service.InsideAccountService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;



@RestController
@RequestMapping("/api/account")
public class InsideAccountController {
    private final InsideAccountService service;


    public InsideAccountController(InsideAccountService service) {
        this.service = service;
    }

    @GetMapping("/info")
    public AccountInfoResponse accountInfo(Authentication authentication) {
        return service.accountInfo(authentication.getName());
    }
}