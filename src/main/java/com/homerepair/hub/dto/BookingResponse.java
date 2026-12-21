package com.homerepair.hub.dto;

import com.homerepair.hub.domain.Booking;
import com.homerepair.hub.domain.BookingStatus;
import com.homerepair.hub.domain.ServiceCategory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record BookingResponse(
        Long id,
        Long repairRequestId,
        String requestTitle,
        ServiceCategory requestCategory,
        String area,
        String exactAddress,
        Long acceptedQuoteId,
        Long customerId,
        String customerName,
        Long providerId,
        String providerName,
        BigDecimal agreedPrice,
        LocalDate agreedDate,
        BookingStatus status,
        Instant startedAt,
        Instant completedAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static BookingResponse from(Booking booking) {
        return new BookingResponse(
                booking.getId(),
                booking.getRepairRequest().getId(),
                booking.getRepairRequest().getTitle(),
                booking.getRepairRequest().getCategory(),
                booking.getRepairRequest().getArea(),
                booking.getRepairRequest().getExactAddress(),
                booking.getAcceptedQuote().getId(),
                booking.getCustomer().getId(),
                booking.getCustomer().getFullName(),
                booking.getProvider().getId(),
                booking.getProvider().getFullName(),
                booking.getAgreedPrice(),
                booking.getAgreedDate(),
                booking.getStatus(),
                booking.getStartedAt(),
                booking.getCompletedAt(),
                booking.getCreatedAt(),
                booking.getUpdatedAt()
        );
    }
}
