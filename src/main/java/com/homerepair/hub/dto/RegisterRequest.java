package com.homerepair.hub.dto;

import com.homerepair.hub.domain.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 120, message = "Full name must be at most 120 characters")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        @Size(max = 180, message = "Email must be at most 180 characters")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 100, message = "Password must be between 8 and 100 characters")
        String password,

        @NotNull(message = "Role is required (CUSTOMER or PROVIDER)")
        Role role,

        @Size(max = 30, message = "Phone must be at most 30 characters")
        String phone,

        @Size(max = 120, message = "Service area must be at most 120 characters")
        String serviceArea,

        @Size(max = 80, message = "Specialty must be at most 80 characters")
        String specialty
) {
}
