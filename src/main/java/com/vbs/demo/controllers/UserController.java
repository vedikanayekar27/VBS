package com.vbs.demo.controllers;

import com.vbs.demo.dto.DisplayDto;
import com.vbs.demo.dto.LoginDto;
import com.vbs.demo.dto.UpdateDto;
import com.vbs.demo.models.History;
import com.vbs.demo.models.Transactions;
import com.vbs.demo.models.User;
import com.vbs.demo.repositories.HistoryRepo;
import com.vbs.demo.repositories.TransactionsRepo;
import com.vbs.demo.repositories.UserRepo;
import com.vbs.demo.services.AccountService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

        import java.util.List;

@RestController
@CrossOrigin(origins = "*")
public class UserController {
    @Autowired
    UserRepo userRepo;

    @Autowired
    HistoryRepo historyRepo;

    @Autowired
    TransactionsRepo transactionsRepo;

    @Autowired
    AccountService accountService;

    @Value("${vbs.admin.code:Secret}")
    String adminCode;

    @PostMapping("/register")
    public String register(@RequestBody User user)
    {
        if(userRepo.findByUsername(user.getUsername())!=null) return "Username already exists";
        if(userRepo.findByEmail(user.getEmail())!=null) return "Email already exists";
        accountService.prepareNewUser(user);
        user.setBalance(0);
        userRepo.save(user);
        return "Successfully Registered";
    }

    @PostMapping("/login")
    public String login(@RequestBody LoginDto u)
    {
        User user = userRepo.findByUsername(u.getUsername());
        if(user==null)
        {
            return "User not found";
        }
        if(!u.getPassword().equals(user.getPassword()))
        {
            return "Incorrect Password";
        }
        if(!u.getRole().equals(user.getRole()))
        {
            return "Incorrect Role";
        }
        if(user.getRole().equalsIgnoreCase("admin") && !adminCode.equals(u.getAdminCode()))
        {
            return "Incorrect Admin Code";
        }
        return String.valueOf(user.getId());
    }

    @GetMapping("/get-details/{id}")
    public DisplayDto display(@PathVariable int id)
    {
        User user = userRepo.findById(id)
                .orElseThrow(()-> new RuntimeException("User not found"));
        if(user.getCardNumber()==null)
        {
            accountService.giveCard(user);
            userRepo.save(user);
        }
        DisplayDto displayDto = new DisplayDto();
        displayDto.setUsername(user.getUsername());
        displayDto.setBalance(user.getBalance());
        displayDto.setName(user.getName());
        displayDto.setStatus(user.getStatus()==null ? "ACTIVE" : user.getStatus());
        displayDto.setHasPin(user.hasPin());
        displayDto.setCardNumber(user.getCardNumber());
        displayDto.setCardExpiry(user.getCardExpiry());
        displayDto.setCardBlocked(Boolean.TRUE.equals(user.getCardBlocked()));
        displayDto.setCardBlockedBy(user.getCardBlockedBy());
        return displayDto;
    }

    @PostMapping("/update")
    public String update(@RequestBody UpdateDto obj)
    {
        User user = userRepo.findById(obj.getId())
                .orElseThrow(()-> new RuntimeException("User not found"));
        if(obj.getKey().equalsIgnoreCase("name"))
        {
            if(user.getName().equalsIgnoreCase(obj.getValue())) return "Name Cannot be same";
            user.setName(obj.getValue());
        }
        else if (obj.getKey().equalsIgnoreCase("password"))
        {
            if(user.getPassword().equals(obj.getValue())) return "Password Cannot be same";
            user.setPassword(obj.getValue());
        }
        else if (obj.getKey().equalsIgnoreCase("email"))
        {
            if(user.getEmail().equalsIgnoreCase(obj.getValue())) return "Email Cannot be same";
            User user2 = userRepo.findByEmail(obj.getValue());
            if ( user2 != null ) return "Email Already Exists";
            user.setEmail(obj.getValue());
        }
        else
        {
            return "Invalid key";
        }
        userRepo.save(user);
        return "Update Completed Successfully";
    }

    @GetMapping("/users")
    public List<User> getAllusers(@RequestParam String sortBy, @RequestParam String order)
    {
        Sort sort;
        if (order.equals("desc"))
        {
            sort = Sort.by(sortBy).descending();
        }
        else
        {
            sort = Sort.by(sortBy).ascending();
        }
        List<User> list = userRepo.findAllByRole("customer",sort);
        for(User x : list)
        {
            if(x.getCardNumber()==null)
            {
                accountService.giveCard(x);
                userRepo.save(x);
            }
        }
        return list;
    }

    @GetMapping("/users/{keyword}")
    public List<User> searchUser(@PathVariable String keyword)
    {
        return userRepo.findAllByUsernameContainingIgnoreCaseAndRole(keyword,"customer");
    }

    @PostMapping("/add/{adminId}")
    public String adduser(@RequestBody User user, @PathVariable int adminId)
    {
        User admin = userRepo.findById(adminId).orElse(null);
        if(admin==null || !admin.getRole().equalsIgnoreCase("admin")) return "Admins only";
        if(userRepo.findByUsername(user.getUsername())!=null) return "Username already exists";
        if(userRepo.findByEmail(user.getEmail())!=null) return "Email already exists";
        accountService.prepareNewUser(user);   // NEW
        userRepo.save(user);
        History h1 = new History();
        h1.setDescription("Admin "+adminId+" created user "+user.getUsername());
        historyRepo.save(h1);

        Transactions t = new Transactions();
        t.setAmount(user.getBalance());
        t.setCurrBalance(user.getBalance());
        t.setDescription("Rs "+user.getBalance()+" Deposited Successfully");
        t.setUserId(user.getId());
        transactionsRepo.save(t);
        return "User created Successfully";
    }

    @GetMapping("/histories")
    public List<History> getHistory()
    {
        return historyRepo.findAll();
    }

    @DeleteMapping("/delete-user/{userId}/admin/{adminId}")
    public String deleteUser(@PathVariable int userId,@PathVariable int adminId)
    {
        User admin = userRepo.findById(adminId).orElse(null);
        if(admin==null || !admin.getRole().equalsIgnoreCase("admin")) return "Admins only";
        if(userId==adminId) return "You cannot delete your own account";
        User user = userRepo.findById(userId)
                .orElseThrow(()->new RuntimeException("User not found"));
        if(user.getBalance()>0) return "Please empty account to delete";
        History h1 = new History();
        h1.setDescription("Admin "+adminId+" deleted user "+user.getUsername());
        historyRepo.save(h1);
        userRepo.delete(user);
        return "User deleted Successfully";
    }
}