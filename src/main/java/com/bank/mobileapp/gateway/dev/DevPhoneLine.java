package com.bank.mobileapp.gateway.dev;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "dev_phone_lines")
@Getter
@Setter
@NoArgsConstructor
public class DevPhoneLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "phone_number", nullable = false, unique = true, length = 10)
    private String phoneNumber;

    @Column(name = "operator_code", nullable = false, length = 10)
    private String operatorCode;

    @Column(name = "airtime_balance", nullable = false, precision = 19, scale = 2)
    private BigDecimal airtimeBalance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private DevLineBehavior behavior;
}