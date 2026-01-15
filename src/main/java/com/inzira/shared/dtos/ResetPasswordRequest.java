package com.inzira.shared.dtos;
import lombok.Data;

@Data
public class ResetPasswordRequest {
    private String token;
    private String otp;
    private String email;
    private String newPassword;
}