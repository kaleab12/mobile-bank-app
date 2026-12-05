package com.bank.mobileapp.service;

import com.bank.mobileapp.dto.LoginRequest;
import com.bank.mobileapp.dto.SignupRequest;
import com.bank.mobileapp.exception.AccountNotFoundException;
import com.bank.mobileapp.exception.InvalidInputException;
import com.bank.mobileapp.exception.UserAlreadyExistsException;
import com.bank.mobileapp.model.MainBank;
import com.bank.mobileapp.model.MobileBank;
import com.bank.mobileapp.repository.MainBankRepo;
import com.bank.mobileapp.repository.MobileBankRepo;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// SignUpAndLoginService (Phase 1, temporary, replaced in Phase 2)
@Service
public class SignUpAndLoginService {

    private final MobileBankRepo mobileBankRepo;
    private final MainBankRepo mainBankRepo;
    private final AuthenticationManager manager;
    private final JwtService jwtService;
    private final PasswordEncoder encoder;

    public SignUpAndLoginService(MobileBankRepo mobileBankRepo, MainBankRepo mainBankRepo,
                                 AuthenticationManager manager, JwtService jwtService,
                                 PasswordEncoder encoder) {
        this.mobileBankRepo = mobileBankRepo;
        this.mainBankRepo = mainBankRepo;
        this.manager = manager;
        this.jwtService = jwtService;
        this.encoder = encoder;
    }

    @Transactional
    public String register(SignupRequest request) {
        if (request == null
                || request.username() == null || request.username().isBlank()
                || request.password() == null || request.password().isBlank()) {
            throw new InvalidInputException("invaild input");
        }
        String username = request.username().trim();
        MainBank mainBank = mainBankRepo.findByUsername(username)
                .orElseThrow(() -> new AccountNotFoundException("your account is not found"));
        if (mobileBankRepo.existsByUsername(username)) {
            throw new UserAlreadyExistsException("you are already registered, please login");
        }
        MobileBank mobileBank = new MobileBank();
        mobileBank.setUsername(mainBank.getUsername());
        mobileBank.setPassword(encoder.encode(request.password()));
        mobileBank.setMainBank(mainBank);
        mobileBankRepo.save(mobileBank);
        return "sign up completed successfully " + mobileBank.getUsername()
                + ", your account number is " + mainBank.getAccountNumber();
    }

    public String login(LoginRequest request) {
        if (request == null || request.username() == null || request.password() == null) {
            throw new InvalidInputException("invaild input");
        }
        String username = request.username().trim();
        manager.authenticate(new UsernamePasswordAuthenticationToken(username, request.password()));
        return jwtService.tokenGenerator(username);
    }
}