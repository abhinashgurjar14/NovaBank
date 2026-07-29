package com.novabank.repository;

import com.novabank.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    User findByUsername(String username);
    List<User> findByRole(String role);

    // Exact match ke liye (Controller ise use karega)
    User findByAccountNumber(String accountNumber);

    // Case-insensitive search ke liye
    User findByAccountNumberIgnoreCase(String accountNumber);
}