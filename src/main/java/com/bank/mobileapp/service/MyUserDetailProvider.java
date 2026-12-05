package com.bank.mobileapp.service;


import com.bank.mobileapp.model.MobileBank;
import com.bank.mobileapp.model.UserProperties;
import com.bank.mobileapp.repository.MobileBankRepo;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class MyUserDetailProvider implements UserDetailsService {
    private final MobileBankRepo mobileBankRepo;

    public MyUserDetailProvider(MobileBankRepo mobileBankRepo) {
        this.mobileBankRepo = mobileBankRepo;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        MobileBank user = mobileBankRepo.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
        return new  UserProperties(user);
    }
}
