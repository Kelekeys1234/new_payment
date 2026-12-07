package com.example.payment.dto;

import com.example.payment.model.MemberType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * Payload for editing an existing user's registration details.
 */
@Data
public class UpdateUserRequest {

    @NotBlank(message = "Created by is required")
    private String createdBy;

    @NotBlank(message = "Full name is required")
    private String fullName;

    private String email;

    private String phoneNumber;

    @NotBlank(message = "Address is required")
    private String address;

    @NotNull(message = "Member/Worker is required")
    private MemberType memberType;
}
