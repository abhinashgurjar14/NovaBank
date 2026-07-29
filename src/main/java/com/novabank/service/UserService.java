package com.novabank.service;

import com.novabank.entity.User;
import com.novabank.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository userRepository;

    @Autowired
    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public void registerUser(User user) {
        userRepository.save(user);
    }

    // ⭐ Updated Logic: Blocked check add kiya gaya hai
    public String checkLogin(String username, String password) {
        User user = userRepository.findByUsername(username);

        if (user == null) {
            return "WRONG_USERNAME"; // Username DB mein nahi mila
        }

        // 1. Pehle check karo ki account blocked toh nahi hai
        if (user.isBlocked()) {
            return "ACCOUNT_BLOCKED"; 
        }

        // 2. Phir password check karo
        if (!user.getPassword().equals(password)) {
            return "WRONG_PASSWORD"; // Password galat hai
        }

        return "SUCCESS"; // Sab sahi hai
    }
}