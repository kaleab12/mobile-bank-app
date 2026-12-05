package com.bank.mobileapp.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
@Entity
@Data
@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "main_bank")
public class MainBank {
    @Id
    @Column(name ="account_number" ,nullable = false ,updatable = false, length = 10)
    private String accountNumber;
    @Column(unique = true, nullable = false)
    private String username;
    @Column(unique = true, nullable = false)
    private String email;
    @Column(name = "phone_number",unique = true, nullable = false,length = 10)
    private String phoneNumber;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;
    @Version
    private Long version;


}
