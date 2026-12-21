package com.homerepair.hub.dto;

import com.homerepair.hub.domain.Quote;
import com.homerepair.hub.domain.QuoteStatus;
import com.homerepair.hub.domain.RequestStatus;
import com.homerepair.hub.domain.ServiceCategory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record QuoteResponse(
        Long id,
        Long repairRequestId,
        String requestTitle,
        ServiceCategory requestCategory,
        String requestArea,
        RequestStatus requestStatus,
        Long providerId,
        String providerName,
        String providerSpecialty,
        BigDecimal price,
        LocalDate proposedDate,
        String message,
        QuoteStatus status,
        Instant createdAt,
        Instant updatedAt
) {
    public static QuoteResponse from(Quote quote) {
        return new QuoteResponse(
                quote.getId(),
                quote.getRepairRequest().getId(),
                quote.getRepairRequest().getTitle(),
                quote.getRepairRequest().getCategory(),
                quote.getRepairRequest().getArea(),
                quote.getRepairRequest().getStatus(),
                quote.getProvider().getId(),
                quote.getProvider().getFullName(),
                quote.getProvider().getSpecialty(),
                quote.getPrice(),
                quote.getProposedDate(),
                quote.getMessage(),
                quote.getStatus(),
                quote.getCreatedAt(),
                quote.getUpdatedAt()
        );
    }
}
