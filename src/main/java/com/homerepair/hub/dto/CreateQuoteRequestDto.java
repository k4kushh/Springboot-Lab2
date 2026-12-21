package com.homerepair.hub.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateQuoteRequestDto(
        @NotNull(message = "Price is required")
        @DecimalMin(value = "0.01", message = "Price must be greater than 0")
        @Digits(integer = 10, fraction = 2, message = "Price must have at most 10 integer digits and 2 decimals")
        BigDecimal price,

        @NotNull(message = "Proposed date is required")
        @FutureOrPresent(message = "Proposed date must be today or in the future")
        LocalDate proposedDate,

        @Size(max = 1000, message = "Message must be at most 1000 characters")
        String message
) {
}
