package com.novabank.controller;

import com.novabank.entity.User;
import com.novabank.entity.Transaction;
import com.novabank.repository.TransactionRepository;
import com.novabank.repository.UserRepository;
import com.novabank.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

@Controller
public class UserController {

    private final UserService userService;
    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;

    @Autowired
    public UserController(UserService userService, UserRepository userRepository, TransactionRepository transactionRepository) {
        this.userService = userService;
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
    }

    @GetMapping("/")
    public String home() { return "index"; }

    // --- REGISTRATION LOGIC ---
    @GetMapping("/register")
    public String showRegisterPage(Model model) {
        model.addAttribute("user", new User());
        return "Register";
    }

    @PostMapping("/register")
    public String registerUser(@ModelAttribute("user") User user, 
                               @RequestParam(value = "bankKey", required = false) String bankKey,
                               Model model) {
        if ("ADMIN".equals(user.getRole())) {
            if (!"NOVA_OFFER_77".equals(bankKey)) {
                model.addAttribute("error", "Unauthorized Key!");
                return "Register";
            }
        } else {
            user.setRole("USER");
        }
        userService.registerUser(user);
        return "redirect:/login";
    }

    // --- LOGIN LOGIC (FIXED FOR OPEN-ACCOUNT ERROR) ---
    @GetMapping("/login")
    public String showLoginPage() { return "Login"; }

    @PostMapping("/login")
    public String loginUser(@RequestParam String username, @RequestParam String password, 
                            @RequestParam String role, Model model) {
        
        String result = userService.checkLogin(username, password);
        
        if (result.equals("SUCCESS")) {
            User user = userRepository.findByUsername(username);
            
            if (user.getRole() == null || !user.getRole().equals(role)) {
                model.addAttribute("error", "Access Denied!");
                return "Login";
            }

            if ("ADMIN".equals(user.getRole())) {
                return "redirect:/admin/dashboard"; 
            }
            
            // Checking if user needs to open an account
            if (user.getAccountNumber() == null || user.getAccountNumber().isEmpty()) {
                // IMPORTANT: Adding user to model so open-account.html doesn't crash
                model.addAttribute("user", user);
                return "open-account"; 
            }
            return "redirect:/dashboard?userId=" + user.getId();
        } 
        
        model.addAttribute("error", "Login Failed: " + result);
        return "Login";
    }

    // --- ACCOUNT GENERATION ---
    @PostMapping("/generate-account")
    public String generateAccount(@RequestParam Long userId, @RequestParam String fatherName,
                                  @RequestParam String aadhaarNumber, @RequestParam String panNumber,
                                  @RequestParam String accountType, Model model) {
        User user = userRepository.findById(userId).orElse(null);
        if (user != null) {
            user.setFatherName(fatherName);
            user.setAadhaarNumber(aadhaarNumber); 
            user.setPanNumber(panNumber.toUpperCase());
            user.setAccountType(accountType);
            user.setAccountNumber("NOVA" + (10000000 + new Random().nextInt(90000000)));
            user.setBalance(1000.0);
            userRepository.save(user);
            return "redirect:/dashboard?userId=" + user.getId();
        }
        return "redirect:/login";
    }

    // --- DASHBOARD & HISTORY ---
    @GetMapping("/dashboard")
    public String showDashboard(@RequestParam Long userId, Model model) {
        User user = userRepository.findById(userId).orElse(null);
        if (user != null) {
            model.addAttribute("user", user);
            List<Transaction> userTransactions = transactionRepository.findByAccountNumber(user.getAccountNumber());
            model.addAttribute("transactions", userTransactions);
            return "dashboard";
        }
        return "redirect:/login";
    }

    @GetMapping("/transactions")
    public String showAllTransactions(@RequestParam Long userId, Model model) {
        User user = userRepository.findById(userId).orElse(null);
        if (user != null) {
            List<Transaction> allTxns = transactionRepository.findByAccountNumber(user.getAccountNumber());
            model.addAttribute("user", user);
            model.addAttribute("transactions", allTxns);
            return "transactions-history";
        }
        return "redirect:/login";
    }

    // --- MONEY TRANSFER ---
    @GetMapping("/transfer")
    public String showTransferPage(@RequestParam Long userId, Model model) {
        User user = userRepository.findById(userId).orElse(null);
        if (user != null) {
            model.addAttribute("user", user);
            return "transfer"; 
        }
        return "redirect:/login";
    }

    @PostMapping("/perform-transfer")
    public String performTransfer(@RequestParam Long senderId, 
                                  @RequestParam String recipientAccount, 
                                  @RequestParam Double amount,
                                  @RequestParam String remarks,
                                  Model model) {
        User sender = userRepository.findById(senderId).orElse(null);
        User recipient = userRepository.findByAccountNumberIgnoreCase(recipientAccount);

        if (sender != null && recipient != null && sender.getBalance() >= amount) {
            // Prevent self-transfer
            if(sender.getAccountNumber().equals(recipient.getAccountNumber())) {
                return "redirect:/transfer?userId=" + senderId + "&error=SameAccount";
            }

            sender.setBalance(sender.getBalance() - amount);
            recipient.setBalance(recipient.getBalance() + amount);
            
            userRepository.save(sender);
            userRepository.save(recipient);

            Transaction debitTxn = new Transaction();
            debitTxn.setAccountNumber(sender.getAccountNumber());
            debitTxn.setEntity("To: " + recipient.getFullName());
            debitTxn.setAmount(amount);
            debitTxn.setType("Debit");
            debitTxn.setDate(LocalDateTime.now());
            transactionRepository.save(debitTxn);

            Transaction creditTxn = new Transaction();
            creditTxn.setAccountNumber(recipient.getAccountNumber());
            creditTxn.setEntity("From: " + sender.getFullName());
            creditTxn.setAmount(amount);
            creditTxn.setType("Credit");
            creditTxn.setDate(LocalDateTime.now());
            transactionRepository.save(creditTxn);

            return "redirect:/dashboard?userId=" + sender.getId();
        }

        return "redirect:/transfer?userId=" + senderId + "&error=InvalidDetails";
    }

    // --- SETTINGS & PASSWORD ---
    @GetMapping("/settings")
    public String showSettingsPage(@RequestParam Long userId, Model model) {
        User user = userRepository.findById(userId).orElse(null);
        if (user != null) {
            model.addAttribute("user", user);
            return "settings";
        }
        return "redirect:/login";
    }

    @PostMapping("/change-password")
    public String changePassword(@RequestParam Long userId, 
                                 @RequestParam String currentPassword, 
                                 @RequestParam String newPassword, 
                                 @RequestParam String confirmPassword, 
                                 Model model) {
        User user = userRepository.findById(userId).orElse(null);
        if (user != null) {
            model.addAttribute("user", user);
            if (!user.getPassword().equals(currentPassword)) {
                model.addAttribute("error", "The current password is incorrect.");
                return "settings";
            }
            if (!newPassword.equals(confirmPassword)) {
                model.addAttribute("error", "The new passwords do not match.");
                return "settings";
            }
            user.setPassword(newPassword);
            userRepository.save(user);
            model.addAttribute("success", "Password updated successfully!");
            return "settings";
        }
        return "redirect:/login";
    }

    // --- FORGOT PASSWORD FLOW ---
    @GetMapping("/forgot-password")
    public String showForgotPassword() { return "forgot-password"; }

    @PostMapping("/verify-user")
    public String verifyUser(@RequestParam String username, @RequestParam String email, Model model) {
        User user = userRepository.findByUsername(username);
        if (user != null && user.getEmail().equalsIgnoreCase(email)) {
            model.addAttribute("userId", user.getId());
            return "reset-password";
        }
        model.addAttribute("error", "User details not found or incorrect.");
        return "forgot-password";
    }

    @PostMapping("/reset-password")
    public String handleResetPassword(@RequestParam Long userId, 
                                      @RequestParam String newPassword, 
                                      @RequestParam String confirmPassword, 
                                      Model model) {
        if (!newPassword.equals(confirmPassword)) {
            model.addAttribute("userId", userId);
            model.addAttribute("error", "Passwords do not match.");
            return "reset-password";
        }
        User user = userRepository.findById(userId).orElse(null);
        if (user != null) {
            user.setPassword(newPassword);
            userRepository.save(user);
            return "redirect:/login?success=PasswordReset";
        }
        return "redirect:/login";
    }

    // --- CONTACT & LOGOUT ---
    @GetMapping("/contact")
    public String showContactPage() { return "contact"; }

    @GetMapping("/logout")
    public String logout() { return "redirect:/login"; }
}