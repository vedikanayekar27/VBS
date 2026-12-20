package com.vbs.demo.services;

import com.vbs.demo.models.User;
import com.vbs.demo.repositories.UserRepo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;

@Service
public class AccountService {

    @Autowired
    UserRepo userRepo;

    private final SecureRandom rnd = new SecureRandom();

    public String hashPin(int userId, String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest((userId + ":" + pin).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public void giveCard(User u) {
        String n;
        do {
            StringBuilder b = new StringBuilder("4532");
            for (int i = 0; i < 12; i++) b.append(rnd.nextInt(10));
            n = b.toString();
        } while (userRepo.existsByCardNumber(n));
        u.setCardNumber(n);
        u.setCardExpiry(LocalDate.now().plusYears(5).format(DateTimeFormatter.ofPattern("MM/yy")));
        u.setCardCvv(String.format("%03d", rnd.nextInt(1000)));
    }

    public void prepareNewUser(User u) {
        u.setStatus("ACTIVE");
        u.setTxnPin(null);
        u.setPinAttempts(0);
        u.setPinLockedUntil(null);
        u.setCardBlocked(false);
        u.setCardBlockedBy(null);
        giveCard(u);
    }

    public String checkAccount(User u, boolean needsCard) {
        if ("FROZEN".equals(u.getStatus())) return "Your account is frozen. Please contact the bank admin.";
        if (needsCard && Boolean.TRUE.equals(u.getCardBlocked())) return "Your card is blocked. Unblock it to continue.";
        return null;
    }

    public String verifyPin(User u, String pin) {
        if (u.getTxnPin() == null) return "Please set your PIN first";
        LocalDateTime now = LocalDateTime.now();
        if (u.getPinLockedUntil() != null && u.getPinLockedUntil().isAfter(now)) {
            long mins = Duration.between(now, u.getPinLockedUntil()).toMinutes() + 1;
            return "PIN is locked. Try again in " + mins + " min";
        }
        if (u.getTxnPin().equals(hashPin(u.getId(), pin == null ? "" : pin))) {
            u.setPinAttempts(0);
            u.setPinLockedUntil(null);
            userRepo.save(u);
            return null;
        }
        int attempts = (u.getPinAttempts() == null ? 0 : u.getPinAttempts()) + 1;
        String msg;
        if (attempts >= 3) {
            u.setPinAttempts(0);
            u.setPinLockedUntil(now.plusMinutes(5));
            msg = "Too many wrong attempts. PIN locked for 5 minutes";
        } else {
            u.setPinAttempts(attempts);
            msg = "Wrong PIN. " + (3 - attempts) + " attempts left";
        }
        userRepo.save(u);
        return msg;
    }
}