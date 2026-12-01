package com.example.payment.dto;

import jakarta.validation.constraints.NotBlank;
import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;

@Data
public class LoginRequest {

    @NotBlank(message = "Email or phone number is required")
    @JsonAlias("phoneNumber")
    private String identifier;

    @NotBlank(message = "Password is required")
    private String password;
}
