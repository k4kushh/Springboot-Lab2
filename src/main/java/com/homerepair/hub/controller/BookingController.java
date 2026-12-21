package com.homerepair.hub.controller;

import com.homerepair.hub.dto.BookingResponse;
import com.homerepair.hub.dto.PageResponse;
import com.homerepair.hub.security.UserPrincipal;
import com.homerepair.hub.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bookings")
@Tag(name = "Bookings", description = "Track booked jobs through Scheduled -> In Progress -> Completed")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping("/mine")
    @Operation(summary = "List bookings belonging to the authenticated customer or provider")
    public ResponseEntity<PageResponse<BookingResponse>> listMine(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return ResponseEntity.ok(bookingService.listMine(principal.getId(), pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get booking details (customer and booked provider only)")
    public ResponseEntity<BookingResponse> getById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(bookingService.getById(id, principal.getId()));
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("hasRole('PROVIDER')")
    @Operation(summary = "Start a scheduled booking (booked provider only)")
    public ResponseEntity<BookingResponse> start(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(bookingService.startBooking(id, principal.getId()));
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasRole('PROVIDER')")
    @Operation(summary = "Complete an in-progress booking (booked provider only)")
    public ResponseEntity<BookingResponse> complete(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(bookingService.completeBooking(id, principal.getId()));
    }
}
