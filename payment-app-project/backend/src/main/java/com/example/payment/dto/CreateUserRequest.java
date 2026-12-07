package com.example.payment.dto;

import com.example.payment.model.MemberType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * Payload for registering a new user (member or worker).
 */
@Data
public class CreateUserRequest {

    @NotBlank(message = "Created by is required")
    private String createdBy;

    @NotBlank(message = "Full name is required")
    private String fullName;

    @NotBlank(message = "Email address or phone number is required")
    private String contact;

    @NotBlank(message = "Address is required")
    private String address;

    @NotNull(message = "Member/Worker is required")
    private MemberType memberType;
}
