package com.bank.mobileapp.model;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class UserProperties implements UserDetails {
    private final MobileBank mobileBank;
    public UserProperties(MobileBank mobileBank) {
        this.mobileBank = mobileBank;
    }
    public MobileBank getMobileBank() {
        return mobileBank;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("User"));
    }

    @Override
    public @Nullable String getPassword() {
        return mobileBank.getPassword();
    }

    @Override
    public String getUsername() {
        return mobileBank.getUsername();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
