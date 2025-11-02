package com.krushimitra.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional; // <-- Zaroori Import!

import com.krushimitra.entity.User;
import com.krushimitra.repository.UserRepository;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private Emailservice emailService;

    // Inject the password encoder (Needed for /register and /reset-password)
    @Autowired
    private PasswordEncoder passwordEncoder;

    // --- Original Utility Methods ---

    // Get all users
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    /**
     * Create or update user. This is wrapped in a separate transaction
     * to ensure saving is committed, even if the subsequent email fails.
     */
    @Transactional // <--- FINAL FIX: Separate Transaction for saving token
    public User saveUser(User user) {
        return userRepository.save(user);
    }

    // Delete user by ID
    public void deleteUser(Long id) {
        userRepository.deleteById(id);
    }

    // Find user by username (Needed for /login)
    public Optional<User> findByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    // Find user by email (Needed for /register and /forgot-password)
    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    // Get user by ID
    public Optional<User> getUserById(Long id) {
        return userRepository.findById(id);
    }

    // --- FORGOT PASSWORD (Part 1: Initiation) ---

    /**
     * Finds the user by email, generates a reset token, commits the token
     * to the database, and then attempts to send the email.
     */
    public void initiatePasswordReset(String email) {
        Optional<User> userOptional = userRepository.findByEmail(email);

        if (userOptional.isPresent()) {
            User user = userOptional.get();

            String token = UUID.randomUUID().toString();

            user.setResetToken(token);
            user.setResetTokenExpiryTime(LocalDateTime.now().plusHours(24));

            // 1. Token save kiya. Calling 'this.saveUser(user)' ensures the
            //    @Transactional method is called, committing the save.
            this.saveUser(user);

            try {
                // 2. Email bhejne ko try-catch mein rakhein.
                //    Agar yeh fail bhi ho, toh token DB mein rahega.
                emailService.sendResetPasswordEmail(user.getEmail(), token);
            } catch (Exception e) {
                // Log the error but suppress the exception to prevent rollback
                System.err.println("--- FATAL MAIL ERROR ---");
                System.err.println("Transaction Rollback avoided. Error sending email: " + e.getMessage());
            }
        }
    }

    // --- FORGOT PASSWORD (Part 2: Reset) ---

    /**
     * Validates the token and resets the user's password.
     */
    @Transactional
    public String resetPassword(String token, String newPassword) {
        // 1. Find user by reset token
        Optional<User> userOptional = userRepository.findByResetToken(token);

        if (!userOptional.isPresent()) {
            return "Invalid or missing token.";
        }

        User user = userOptional.get();

        // 2. Check if the token has expired
        if (user.getResetTokenExpiryTime() != null && user.getResetTokenExpiryTime().isBefore(LocalDateTime.now())) {
            user.setResetToken(null);
            user.setResetTokenExpiryTime(null);
            userRepository.save(user);
            return "Token has expired. Please request a new password reset link.";
        }

        // 3. Hash and save the new password
        String encodedPassword = passwordEncoder.encode(newPassword);
        user.setPassword(encodedPassword);

        // 4. Clear the reset token fields after successful reset
        user.setResetToken(null);
        user.setResetTokenExpiryTime(null);
        userRepository.save(user);

        return "Password reset successfully.";
    }
}