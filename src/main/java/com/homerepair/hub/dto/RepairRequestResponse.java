package com.homerepair.hub.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.homerepair.hub.domain.RepairRequest;
import com.homerepair.hub.domain.RequestStatus;
import com.homerepair.hub.domain.ServiceCategory;

import java.time.Instant;
import java.time.LocalDate;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record RepairRequestResponse(
        Long id,
        Long customerId,
        String customerName,
        String title,
        String description,
        ServiceCategory category,
        String area,
        String exactAddress,
        boolean addressVisible,
        LocalDate preferredDate,
        String photoUrl,
        RequestStatus status,
        Instant createdAt,
        Instant updatedAt
) {
    public static RepairRequestResponse from(RepairRequest request, boolean includeExactAddress) {
        return new RepairRequestResponse(
                request.getId(),
                request.getCustomer().getId(),
                request.getCustomer().getFullName(),
                request.getTitle(),
                request.getDescription(),
                request.getCategory(),
                request.getArea(),
                includeExactAddress ? request.getExactAddress() : null,
                includeExactAddress,
                request.getPreferredDate(),
                request.hasPhoto() ? "/api/requests/" + request.getId() + "/photo" : null,
                request.getStatus(),
                request.getCreatedAt(),
                request.getUpdatedAt()
        );
    }
}
