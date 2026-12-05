package com.bank.mobileapp.controller;

import com.bank.mobileapp.dto.LoginRequest;
import com.bank.mobileapp.dto.SignupRequest;
import com.bank.mobileapp.service.SignUpAndLoginService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// SignupAndLoginController (Phase 1)
@RestController
@RequestMapping("/api/auth")
public class SignupAndLoginController {

    private final SignUpAndLoginService service;

    public SignupAndLoginController(SignUpAndLoginService service) {
        this.service = service;
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> signUp(@RequestBody SignupRequest request) {
        return Map.of("message", service.register(request));
    }

    @PostMapping("/login")
    public Map<String, String> login(@RequestBody LoginRequest request) {
        return Map.of("token", service.login(request));
    }
}