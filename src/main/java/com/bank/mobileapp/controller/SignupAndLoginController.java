package com.bank.mobileapp.controller;

import com.bank.mobileapp.dto.LoginRequest;
import com.bank.mobileapp.dto.ResendCodeRequest;
import com.bank.mobileapp.dto.SignupRequest;
import com.bank.mobileapp.dto.VerifyCodeRequest;
import com.bank.mobileapp.service.SignUpAndLoginService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class SignupAndLoginController {

    private static final String CODE_SENT = "if the details are correct, a code was sent";

    private final SignUpAndLoginService service;

    public SignupAndLoginController(SignUpAndLoginService service) {
        this.service = service;
    }

    @PostMapping("/signup/request-code")
    public Map<String, String> requestCode(@RequestBody SignupRequest request) {
        service.requestSignupCode(request);
        return Map.of("message", CODE_SENT);
    }

    @PostMapping("/signup/verify")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> verify(@RequestBody VerifyCodeRequest request) {
        return Map.of("message", service.verifySignup(request));
    }

    @PostMapping("/resend-code")
    public Map<String, String> resend(@RequestBody ResendCodeRequest request) {
        service.resendCode(request.username());
        return Map.of("message", CODE_SENT);
    }

    @PostMapping("/login")
    public Map<String, String> login(@RequestBody LoginRequest request) {
        return Map.of("token", service.login(request));
    }
}