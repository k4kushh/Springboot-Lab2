package com.homerepair.hub.dto;

import com.homerepair.hub.domain.ServiceCategory;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateRepairRequestDto(
        @NotBlank(message = "Title is required")
        @Size(max = 150, message = "Title must be at most 150 characters")
        String title,

        @NotBlank(message = "Description is required")
        @Size(max = 2000, message = "Description must be at most 2000 characters")
        String description,

        @NotNull(message = "Category is required")
        ServiceCategory category,

        @NotBlank(message = "Area is required")
        @Size(max = 120, message = "Area must be at most 120 characters")
        String area,

        @NotBlank(message = "Exact address is required")
        @Size(max = 300, message = "Exact address must be at most 300 characters")
        String exactAddress,

        @NotNull(message = "Preferred date is required")
        @FutureOrPresent(message = "Preferred date must be today or in the future")
        LocalDate preferredDate
) {
}
