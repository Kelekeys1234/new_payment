package com.example.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;

@Data
public class ActivateAccountRequest {

    @NotBlank(message = "Email or phone number is required")
    @JsonAlias("phoneNumber")
    private String identifier;

    @NotBlank(message = "Verification code is required")
    private String otp;

    @NotBlank(message = "Password is required")
    @Size(min = 8, message = "Password must be at least 8 characters")
    private String password;
}
