package com.vbs.demo.models;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
        import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@AllArgsConstructor
@NoArgsConstructor
@Data
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    int id;
    @Column(nullable = false,unique = true)
    String username;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Column(nullable = false)
    String password;
    @Column(nullable = false,unique = true)
    String email;
    @Column(nullable = false)
    String name;
    @Column(nullable = false)
    String role;
    @Column(nullable = false)
    double balance;

    String status;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Column(length = 255)
    String txnPin;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    Integer pinAttempts;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    LocalDateTime pinLockedUntil;

    String cardNumber;
    String cardExpiry;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    String cardCvv;
    Boolean cardBlocked;
    String cardBlockedBy;

    @JsonProperty("hasPin")
    public boolean hasPin() {
        return txnPin != null;
    }
}