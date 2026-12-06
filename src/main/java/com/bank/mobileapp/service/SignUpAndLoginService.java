package com.bank.mobileapp.service;

import com.bank.mobileapp.dto.LoginRequest;
import com.bank.mobileapp.dto.SignupRequest;
import com.bank.mobileapp.dto.VerifyCodeRequest;
import com.bank.mobileapp.exception.AccountLockedException;
import com.bank.mobileapp.exception.AccountNotFoundException;
import com.bank.mobileapp.exception.InvalidCodeException;
import com.bank.mobileapp.exception.InvalidInputException;
import com.bank.mobileapp.exception.UserAlreadyExistsException;
import com.bank.mobileapp.model.MainBank;
import com.bank.mobileapp.model.MobileBank;
import com.bank.mobileapp.model.OtpVerification;
import com.bank.mobileapp.otp.OtpService;
import com.bank.mobileapp.repository.MainBankRepo;
import com.bank.mobileapp.repository.MobileBankRepo;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// signup (two steps) and login
@Service
public class SignUpAndLoginService {

    private final MobileBankRepo mobileBankRepo;
    private final MainBankRepo mainBankRepo;
    private final OtpService otpService;
    private final AuthenticationManager manager;
    private final JwtService jwtService;
    private final PasswordEncoder encoder;
    private final LoginAttemptService loginAttemptService;

    public SignUpAndLoginService(MobileBankRepo mobileBankRepo,
                                 MainBankRepo mainBankRepo,
                                 OtpService otpService,
                                 AuthenticationManager manager,
                                 JwtService jwtService,
                                 PasswordEncoder encoder,
                                 LoginAttemptService loginAttemptService) {
        this.mobileBankRepo = mobileBankRepo;
        this.mainBankRepo = mainBankRepo;
        this.otpService = otpService;
        this.manager = manager;
        this.jwtService = jwtService;
        this.encoder = encoder;
        this.loginAttemptService = loginAttemptService;
    }

    // STEP 1: check the account and send a code to the email stored at the bank
    @Transactional
    public void requestSignupCode(SignupRequest request) {
        if (request == null
                || request.username() == null || request.username().isBlank()
                || request.password() == null || request.password().isBlank()) {
            throw new InvalidInputException("invaild input");
        }
        String username = request.username().trim();

        // unknown username: do nothing and return the same response as success
        MainBank mainBank = mainBankRepo.findByUsername(username).orElse(null);
        if (mainBank == null) {
            return;
        }
        if (mobileBankRepo.existsByUsername(username)) {
            throw new UserAlreadyExistsException("you are already registered, please login");
        }
        otpService.issueCode(username, mainBank.getEmail(), encoder.encode(request.password()));
    }

    // STEP 2: confirm the code and create the mobile bank account
    @Transactional(noRollbackFor = InvalidCodeException.class)
    public String verifySignup(VerifyCodeRequest request) {
        if (request == null || request.username() == null || request.code() == null) {
            throw new InvalidInputException("invaild input");
        }
        String username = request.username().trim();

        OtpVerification otp = otpService.verify(username, request.code());

        MainBank mainBank = mainBankRepo.findByUsername(username)
                .orElseThrow(() -> new AccountNotFoundException("your account is not found"));
        if (mobileBankRepo.existsByUsername(username)) {
            throw new UserAlreadyExistsException("you are already registered, please login");
        }

        MobileBank mobileBank = new MobileBank();
        mobileBank.setUsername(mainBank.getUsername());
        mobileBank.setPassword(otp.getPendingPasswordHash());
        mobileBank.setMainBank(mainBank);
        mobileBankRepo.save(mobileBank);

        return "sign up completed successfully " + mobileBank.getUsername()
                + ", your account number is " + mainBank.getAccountNumber();
    }

    public void resendCode(String username) {
        if (username == null || username.isBlank()) {
            throw new InvalidInputException("invaild input");
        }
        String name = username.trim();
        if (mobileBankRepo.existsByUsername(name)) {
            return;   // already registered: nothing to send
        }
        otpService.resend(name);
    }

    // No @Transactional here on purpose: LoginAttemptService opens its own transactions,
    // and a wrapping one would hold a database connection while BCrypt runs.
    public String login(LoginRequest request) {
        if (request == null || request.username() == null || request.password() == null) {
            throw new InvalidInputException("invaild input");
        }
        String username = request.username().trim();

        // checked before the password, so a locked account cannot be guessed during the lock
        if (loginAttemptService.isLocked(username)) {
            throw new AccountLockedException("too many attempts, try again later");
        }

        try {
            manager.authenticate(new UsernamePasswordAuthenticationToken(username, request.password()));
        } catch (BadCredentialsException e) {
            loginAttemptService.recordFailure(username);   // does nothing for unknown usernames
            throw e;
        }

        loginAttemptService.reset(username);
        return jwtService.generateToken(username);
    }
}