package com.bank.mobileapp.gateway.dev;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "dev_banks")
@Getter
@Setter
@NoArgsConstructor
public class DevBank {

    @Id
    @Column(length = 10)
    private String code;

    @Column(nullable = false)
    private String name;
}