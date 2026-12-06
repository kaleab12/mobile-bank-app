package com.bank.mobileapp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "mobile_bank")
@Getter
@Setter
@NoArgsConstructor
public class MobileBank {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false)
    private String password;

    // the real account and balance live in main_bank
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_number", referencedColumnName = "account_number",
            nullable = false, unique = true)
    private MainBank mainBank;

    // "default 0" lets Hibernate add this column to a table that already has rows
    @Column(name = "failed_attempts", nullable = false, columnDefinition = "integer default 0")
    private int failedAttempts;

    @Column(name = "locked_until")
    private Instant lockedUntil;
}