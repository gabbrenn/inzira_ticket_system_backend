package com.inzira.shared.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.inzira.shared.dtos.ChangePasswordRequest;
import com.inzira.shared.entities.User;
import com.inzira.shared.exceptions.ResourceNotFoundException;
import com.inzira.shared.repositories.UserRepository;
import com.inzira.shared.security.JwtUtil;
import com.inzira.shared.dtos.ResetPasswordRequest;

@Service
public class PasswordService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    @Transactional
    public void changePassword(String token, ChangePasswordRequest request) {
        // Extract user info from token
        String email = jwtUtil.getEmailFromToken(token);

        // Find the user
        User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // Verify current password
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }

        // Validate new password
        if (request.getNewPassword() == null || request.getNewPassword().trim().length() < 6) {
            throw new IllegalArgumentException("New password must be at least 6 characters long");
        }

        // Encode new password
        String encodedNewPassword = passwordEncoder.encode(request.getNewPassword());

        // Update password in User table
        user.setPassword(encodedNewPassword);
        userRepository.save(user);
    }

    public String forgotPassword(String email, String provider) {
        // Find the user
        User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // Generate a token or otp for password reset (implementation omitted)
        String resetToken = null;
        String otp = null;

        if (provider.equals("webapp")){
            resetToken = jwtUtil.generateResetPasswordToken(email);
        } else {
            otp = String.valueOf((int)(Math.random() * 900000) + 100000); // Generate a 6-digit OTP
            user.setResetOTP(otp);
            user.setResetOTPGeneratedAt(java.time.LocalDateTime.now());
            user.setResetOTPExpiresAt(java.time.LocalDateTime.now().plusMinutes(30)); // OTP valid for 30 minutes
            userRepository.save(user);
        }

        return provider.equals("webapp") ? resetToken : otp;
    }

    public void resetPassword(ResetPasswordRequest request) {
        
        if (request.getToken() != null) {
            // Validate token
            Boolean isTokenValid = jwtUtil.validateToken(request.getToken());
            if (!isTokenValid) {
                throw new IllegalArgumentException("Invalid or expired token");   
            }

            String email = jwtUtil.getEmailFromToken(request.getToken());
              // Find the user
            User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

            // Validate new password
            if (request.getNewPassword() == null || request.getNewPassword().trim().length() < 6) {
                throw new IllegalArgumentException("New password must be at least 6 characters long");
            }

            // Encode new password
            String encodedNewPassword = passwordEncoder.encode(request.getNewPassword());
            // Update password in User table
            user.setPassword(encodedNewPassword);
            userRepository.save(user); 
        }
        if (request.getOtp() != null) {
            // Find the user
            User user = userRepository.findByEmail(request.getEmail())
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));  
            // Verify OTP
            if (!request.getOtp().equals(user.getResetOTP()) || user.getResetOTPExpiresAt().isBefore(java.time.LocalDateTime.now())) {
                throw new IllegalArgumentException("Invalid or expired OTP");
            }  
            // Validate new password
            if (request.getNewPassword() == null || request.getNewPassword().trim().length() < 6) {
                throw new IllegalArgumentException("New password must be at least 6 characters long");
            }
            // Encode new password
            String encodedNewPassword = passwordEncoder.encode(request.getNewPassword());
            // Update password in User table
            user.setPassword(encodedNewPassword);
            user.setResetOTP(null);
            user.setResetOTPGeneratedAt(null);
            user.setResetOTPExpiresAt(null);
            userRepository.save(user);
        }
}

}