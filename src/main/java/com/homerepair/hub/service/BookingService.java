package com.homerepair.hub.service;

import com.homerepair.hub.domain.Booking;
import com.homerepair.hub.domain.BookingStatus;
import com.homerepair.hub.domain.NotificationType;
import com.homerepair.hub.dto.BookingResponse;
import com.homerepair.hub.dto.PageResponse;
import com.homerepair.hub.exception.ConflictException;
import com.homerepair.hub.exception.ForbiddenException;
import com.homerepair.hub.exception.ResourceNotFoundException;
import com.homerepair.hub.repository.BookingRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final NotificationService notificationService;

    public BookingService(BookingRepository bookingRepository, NotificationService notificationService) {
        this.bookingRepository = bookingRepository;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> listMine(Long userId, Pageable pageable) {
        Page<Booking> page = bookingRepository.findByCustomerIdOrProviderIdOrderByCreatedAtDesc(userId, userId, pageable);
        return PageResponse.from(page.map(BookingResponse::from));
    }

    @Transactional(readOnly = true)
    public BookingResponse getById(Long bookingId, Long callerId) {
        Booking booking = bookingRepository.findWithDetailsById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        boolean isParticipant = booking.getCustomer().getId().equals(callerId)
                || booking.getProvider().getId().equals(callerId);
        if (!isParticipant) {
            throw new ForbiddenException("Only the customer and the booked provider can view this booking");
        }
        return BookingResponse.from(booking);
    }

    @Transactional
    public BookingResponse startBooking(Long bookingId, Long providerId) {
        Booking booking = bookingRepository.findWithDetailsById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        if (!booking.getProvider().getId().equals(providerId)) {
            throw new ForbiddenException("Only the booked provider can start this job");
        }
        if (booking.getStatus() != BookingStatus.SCHEDULED) {
            throw new ConflictException("Only SCHEDULED bookings can be started (current status: " + booking.getStatus() + ")");
        }

        booking.markStarted();

        notificationService.notify(
                booking.getCustomer(),
                NotificationType.BOOKING_STARTED,
                "Job started",
                booking.getProvider().getFullName() + " has started work on \"" + booking.getRepairRequest().getTitle() + "\".",
                "BOOKING",
                booking.getId()
        );

        return BookingResponse.from(booking);
    }

    @Transactional
    public BookingResponse completeBooking(Long bookingId, Long providerId) {
        Booking booking = bookingRepository.findWithDetailsById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        if (!booking.getProvider().getId().equals(providerId)) {
            throw new ForbiddenException("Only the booked provider can complete this job");
        }
        if (booking.getStatus() != BookingStatus.IN_PROGRESS) {
            throw new ConflictException("Only IN_PROGRESS bookings can be completed (current status: " + booking.getStatus() + ")");
        }

        booking.markCompleted();

        notificationService.notify(
                booking.getCustomer(),
                NotificationType.BOOKING_COMPLETED,
                "Job completed",
                booking.getProvider().getFullName() + " marked \"" + booking.getRepairRequest().getTitle() + "\" as completed.",
                "BOOKING",
                booking.getId()
        );

        return BookingResponse.from(booking);
    }
}
