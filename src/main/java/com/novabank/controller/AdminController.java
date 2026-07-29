package com.novabank.controller;

import com.novabank.entity.User;
import com.novabank.entity.Transaction; 
import com.novabank.repository.TransactionRepository;
import com.novabank.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@Controller
@RequestMapping("/admin") 
public class AdminController {

    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;

    @Autowired
    public AdminController(UserRepository userRepository, TransactionRepository transactionRepository) {
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
    }

    @GetMapping("/dashboard")
    public String showAdminDashboard(Model model) {
        List<User> allUsers = userRepository.findByRole("USER");
        model.addAttribute("totalUsers", allUsers.size());
        
        double sum = allUsers.stream()
                .mapToDouble(u -> u.getBalance() != null ? u.getBalance() : 0.0)
                .sum();
        
        model.addAttribute("totalBankBalance", sum);
        model.addAttribute("totalTransactions", transactionRepository.count());
        
        return "admin-dashboard"; 
    }

    @GetMapping("/manage-users")
    public String manageUsers(Model model) {
        List<User> usersOnly = userRepository.findByRole("USER");
        model.addAttribute("users", usersOnly);
        return "manage-users"; 
    }

    @PostMapping("/toggle-block")
    public String toggleBlock(@RequestParam Long userId) {
        User user = userRepository.findById(userId).orElse(null);
        if (user != null) {
            user.setBlocked(!user.isBlocked());
            userRepository.save(user);
        }
        return "redirect:/admin/manage-users";
    }

    @GetMapping("/user-profile")
    public String viewUserProfile(@RequestParam String accountNumber, Model model) {
        String cleanAccNo = (accountNumber != null) ? accountNumber.trim() : "";
        User user = userRepository.findByAccountNumberIgnoreCase(cleanAccNo);
        if (user != null) {
            model.addAttribute("user", user);
            List<Transaction> userTransactions = transactionRepository.findByAccountNumber(user.getAccountNumber());
            model.addAttribute("transactions", userTransactions);
            return "admin-user-detail"; 
        }
        return "redirect:/admin/dashboard?error=UserNotFound";
    }

    @PostMapping("/credit")
    public String creditMoney(@RequestParam String accountNumber, @RequestParam Double amount) {
        String cleanAccNo = (accountNumber != null) ? accountNumber.trim() : "";
        User user = userRepository.findByAccountNumberIgnoreCase(cleanAccNo);
        if (user != null && amount != null && amount > 0) {
            double currentBalance = (user.getBalance() != null) ? user.getBalance() : 0.0;
            double newBalance = currentBalance + amount;
            user.setBalance(newBalance);
            userRepository.save(user);

            // FIXED: Setters use kar rahe hain taaki constructor error na aaye
            Transaction trans = new Transaction();
            trans.setAccountNumber(user.getAccountNumber());
            trans.setEntity("Admin Credit"); 
            trans.setAmount(amount);
            trans.setType("CREDIT");
            trans.setDate(LocalDateTime.now());
            // Note: Agar 'finalBalance' field Transaction class mein nahi hai, to use set nahi karenge.
            
            transactionRepository.save(trans);

            return "redirect:/admin/user-profile?accountNumber=" + user.getAccountNumber() + "&success=Credited";
        }
        return "redirect:/admin/dashboard?error=InvalidTransaction";
    }

    @PostMapping("/debit")
    public String debitMoney(@RequestParam String accountNumber, @RequestParam Double amount) {
        String cleanAccNo = (accountNumber != null) ? accountNumber.trim() : "";
        User user = userRepository.findByAccountNumberIgnoreCase(cleanAccNo);
        if (user != null && amount != null && amount > 0) {
            double currentBalance = (user.getBalance() != null) ? user.getBalance() : 0.0;
            if (currentBalance >= amount) {
                double newBalance = currentBalance - amount;
                user.setBalance(newBalance);
                userRepository.save(user);

                // FIXED: Setters use kar rahe hain
                Transaction trans = new Transaction();
                trans.setAccountNumber(user.getAccountNumber());
                trans.setEntity("Admin Debit");
                trans.setAmount(amount);
                trans.setType("DEBIT");
                trans.setDate(LocalDateTime.now());
                
                transactionRepository.save(trans);

                return "redirect:/admin/user-profile?accountNumber=" + user.getAccountNumber() + "&success=Debited";
            }
            return "redirect:/admin/user-profile?accountNumber=" + user.getAccountNumber() + "&error=InsufficientBalance";
        }
        return "redirect:/admin/dashboard?error=UserNotFound";
    }
}