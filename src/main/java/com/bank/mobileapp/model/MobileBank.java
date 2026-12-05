package com.bank.mobileapp.model;

import jakarta.persistence.*;
import lombok.*;



@Entity
@Table(name="mobile_bank")
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class MobileBank {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false)
    private String password;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_number"
            , referencedColumnName = "account_number", unique = true, nullable = false)
    private MainBank mainBank;
}