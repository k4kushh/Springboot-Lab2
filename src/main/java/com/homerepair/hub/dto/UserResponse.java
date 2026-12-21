package com.homerepair.hub.dto;

import com.homerepair.hub.domain.Role;
import com.homerepair.hub.domain.User;

import java.time.Instant;

public record UserResponse(
        Long id,
        String fullName,
        String email,
        Role role,
        String phone,
        String serviceArea,
        String specialty,
        Instant createdAt
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.getPhone(),
                user.getServiceArea(),
                user.getSpecialty(),
                user.getCreatedAt()
        );
    }
}
