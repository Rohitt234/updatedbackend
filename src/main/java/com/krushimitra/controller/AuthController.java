package com.krushimitra.controller;

import com.krushimitra.entity.User;
import com.krushimitra.entity.UserRole;
import com.krushimitra.security.JwtTokenProvider;
import com.krushimitra.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {

    @Autowired
    private UserService userService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest loginRequest) {
        try {
            Optional<User> userOpt = userService.findByUsername(loginRequest.getUsername());

            if (userOpt.isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Invalid username or password"));
            }

            User user = userOpt.get();

            if (!passwordEncoder.matches(loginRequest.getPassword(), user.getPassword())) {
                return ResponseEntity.badRequest().body(Map.of("error", "Invalid username or password"));
            }

            if (!user.getEnabled()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Account is disabled"));
            }

            String token = jwtTokenProvider.generateTokenFromUsername(user.getUsername());

            Map<String, Object> response = new HashMap<>();
            response.put("token", token);
            response.put("user", Map.of(
                    "id", user.getId(),
                    "username", user.getUsername(),
                    "email", user.getEmail(),
                    "firstName", user.getFirstName(),
                    "lastName", user.getLastName(),
                    "role", user.getRole().name()
            ));

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Login failed: " + e.getMessage()));
        }
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterRequest registerRequest) {
        try {
            // Check if username already exists
            if (userService.findByUsername(registerRequest.getUsername()).isPresent()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Username already exists"));
            }

            // Check if email already exists
            if (userService.findByEmail(registerRequest.getEmail()).isPresent()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Email already exists"));
            }

            User user = new User();
            user.setUsername(registerRequest.getUsername());
            user.setEmail(registerRequest.getEmail());
            user.setPassword(passwordEncoder.encode(registerRequest.getPassword()));
            user.setFirstName(registerRequest.getFirstName());
            user.setLastName(registerRequest.getLastName());
            user.setRole(UserRole.valueOf(registerRequest.getRole()));
            user.setEnabled(true);

            // Set role-specific defaults
            if (user.getRole() == UserRole.EXPERT) {
                user.setIsApproved(false); // Experts need approval
                user.setRating(0.0);
                user.setTotalAnswers(0);
            }

            User savedUser = userService.saveUser(user);

            String token = jwtTokenProvider.generateTokenFromUsername(savedUser.getUsername());

            Map<String, Object> response = new HashMap<>();
            response.put("token", token);
            response.put("user", Map.of(
                    "id", savedUser.getId(),
                    "username", savedUser.getUsername(),
                    "email", savedUser.getEmail(),
                    "firstName", savedUser.getFirstName(),
                    "lastName", savedUser.getLastName(),
                    "role", savedUser.getRole().name()
            ));

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Registration failed: " + e.getMessage()));
        }
    }

    // --- UPDATED: FORGOT PASSWORD REQUEST (Handles Email Failure) ---

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(@RequestBody Map<String, String> request) {
        String email = request.get("email");

        if (email == null || email.trim().isEmpty()) {
            return new ResponseEntity<>(
                    Map.of("error", "Email field is required."),
                    HttpStatus.BAD_REQUEST
            );
        }

        try {
            // Token generate hoga aur DB mein save hoga (agar transaction successful hai).
            // Phir email send ki koshish hogi.
            userService.initiatePasswordReset(email);

            // Security ke liye, hamesha generic success message return karein.
            return new ResponseEntity<>(
                    Map.of("message", "If a matching account was found, a password reset link has been sent to your email."),
                    HttpStatus.OK
            );
        } catch (Exception e) {
            // AGAR email bhejte waqt exception aata hai, woh yahaan catch ho jaayega.
            // Yeh block token save hone ko rollback hone se rokta hai.
            System.err.println("Password Reset Email Failed (Likely due to transaction rollback or MailException): " + e.getMessage());

            // Security ke liye, client ko phir bhi generic success message bhejein.
            return new ResponseEntity<>(
                    Map.of("message", "If a matching account was found, a password reset link has been sent to your email."),
                    HttpStatus.OK
            );
        }
    }

    // --- NEW: PASSWORD RESET CONFIRMATION (Updates Password) ---

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(@RequestBody Map<String, String> request) {
        String token = request.get("token");
        String newPassword = request.get("newPassword");

        if (token == null || newPassword == null || token.trim().isEmpty() || newPassword.trim().isEmpty()) {
            return new ResponseEntity<>(
                    Map.of("error", "Token and new password are required."),
                    HttpStatus.BAD_REQUEST
            );
        }

        // Call the service method to validate the token and update the password.
        String resultMessage = userService.resetPassword(token, newPassword);

        // Check the result from the service layer
        if (resultMessage.contains("successfully")) {
            return new ResponseEntity<>(
                    Map.of("message", resultMessage),
                    HttpStatus.OK
            );
        } else {
            // Invalid token, expired token, or other failure
            return new ResponseEntity<>(
                    Map.of("error", resultMessage),
                    HttpStatus.UNAUTHORIZED
            );
        }
    }

    // Inner classes for request/response
    public static class LoginRequest {
        private String username;
        private String password;

        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
    }

    public static class RegisterRequest {
        private String username;
        private String email;
        private String password;
        private String firstName;
        private String lastName;
        private String role;

        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public String getFirstName() { return firstName; }
        public void setFirstName(String firstName) { this.firstName = firstName; }
        public String getLastName() { return lastName; }
        public void setLastName(String lastName) { this.lastName = lastName; }
        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
    }
}