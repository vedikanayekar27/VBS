package com.vbs.demo.controllers;

import com.vbs.demo.models.History;
import com.vbs.demo.models.User;
import com.vbs.demo.repositories.HistoryRepo;
import com.vbs.demo.repositories.UserRepo;
import com.vbs.demo.services.AccountService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@CrossOrigin(origins = "*")
public class AccountController {

    @Autowired
    UserRepo userRepo;
    @Autowired
    HistoryRepo historyRepo;
    @Autowired
    AccountService acc;

    private ResponseEntity<String> bad(String m) { return ResponseEntity.badRequest().body(m); }

    private User find(Object id) {
        try { return userRepo.findById(Integer.parseInt(String.valueOf(id).trim())).orElse(null); }
        catch (Exception e) { return null; }
    }

    private User admin(Object adminId) {
        User a = find(adminId);
        return (a != null && "admin".equalsIgnoreCase(a.getRole())) ? a : null;
    }

    private void log(String d) {
        History h = new History();
        h.setDescription(d);
        historyRepo.save(h);
    }

    @PostMapping("/pin/set")
    public ResponseEntity<String> setPin(@RequestBody Map<String, Object> m) {
        User u = find(m.get("id"));
        if (u == null) return bad("User not found");
        String pin = String.valueOf(m.get("pin"));
        if (!pin.matches("\\d{4}")) return bad("PIN must be exactly 4 digits");
        if (u.getTxnPin() != null) return bad("PIN is already set");
        u.setTxnPin(acc.hashPin(u.getId(), pin));
        u.setPinAttempts(0);
        userRepo.save(u);
        return ResponseEntity.ok("PIN set successfully");
    }

    @PostMapping("/card/reveal")
    public ResponseEntity<?> reveal(@RequestBody Map<String, Object> m) {
        User u = find(m.get("id"));
        if (u == null || u.getCardNumber() == null) return bad("No card found");
        String err = acc.verifyPin(u, String.valueOf(m.get("pin")));
        if (err != null) return bad(err);
        return ResponseEntity.ok(Map.of("cardNumber", u.getCardNumber(), "cvv", u.getCardCvv()));
    }

    @PostMapping("/card/block")
    public ResponseEntity<String> block(@RequestBody Map<String, Object> m) {
        User u = find(m.get("id"));
        if (u == null) return bad("User not found");
        boolean block = Boolean.parseBoolean(String.valueOf(m.get("block")));
        if (block) {
            if (!Boolean.TRUE.equals(u.getCardBlocked())) {
                u.setCardBlocked(true);
                u.setCardBlockedBy("USER");
                userRepo.save(u);
            }
            return ResponseEntity.ok("Card blocked");
        }
        if (!Boolean.TRUE.equals(u.getCardBlocked())) return ResponseEntity.ok("Card is already active");
        if ("ADMIN".equals(u.getCardBlockedBy())) return bad("This card was blocked by the admin. Please contact the bank.");
        String err = acc.verifyPin(u, String.valueOf(m.get("pin")));   // unblocking needs the PIN
        if (err != null) return bad(err);
        u.setCardBlocked(false);
        u.setCardBlockedBy(null);
        userRepo.save(u);
        return ResponseEntity.ok("Card unblocked");
    }

    @PostMapping("/card/admin-block")
    public ResponseEntity<String> adminBlock(@RequestBody Map<String, Object> m) {
        User a = admin(m.get("adminId"));
        if (a == null) return bad("Admins only");
        User t = find(m.get("userId"));
        if (t == null) return bad("User not found");
        boolean block = Boolean.parseBoolean(String.valueOf(m.get("block")));
        t.setCardBlocked(block);
        t.setCardBlockedBy(block ? "ADMIN" : null);
        userRepo.save(t);
        log("Admin " + a.getId() + (block ? " blocked" : " unblocked") + " the card of " + t.getUsername());
        return ResponseEntity.ok(block ? "Card blocked" : "Card unblocked");
    }

    @PostMapping("/users/{id}/status")
    public ResponseEntity<String> status(@PathVariable int id, @RequestBody Map<String, Object> m) {
        User a = admin(m.get("adminId"));
        if (a == null) return bad("Admins only");
        User t = find(id);
        if (t == null) return bad("User not found");
        String s = String.valueOf(m.get("status")).toUpperCase();
        if (!s.equals("ACTIVE") && !s.equals("FROZEN")) return bad("Invalid status");
        if (t.getId() == a.getId() && s.equals("FROZEN")) return bad("You cannot freeze your own account");
        t.setStatus(s);
        userRepo.save(t);
        log("Admin " + a.getId() + (s.equals("FROZEN") ? " froze " : " unfroze ") + t.getUsername());
        return ResponseEntity.ok("Status updated");
    }
}