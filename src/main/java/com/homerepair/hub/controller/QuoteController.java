package com.homerepair.hub.controller;

import com.homerepair.hub.dto.BookingResponse;
import com.homerepair.hub.dto.CreateQuoteRequestDto;
import com.homerepair.hub.dto.PageResponse;
import com.homerepair.hub.dto.QuoteResponse;
import com.homerepair.hub.security.UserPrincipal;
import com.homerepair.hub.service.QuoteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Quotes", description = "Submit, compare, withdraw, and atomically accept provider quotes")
public class QuoteController {

    private final QuoteService quoteService;

    public QuoteController(QuoteService quoteService) {
        this.quoteService = quoteService;
    }

    @PostMapping("/requests/{requestId}/quotes")
    @PreAuthorize("hasRole('PROVIDER')")
    @Operation(summary = "Submit a quote for an open repair request (max one active quote per provider)")
    public ResponseEntity<QuoteResponse> submitQuote(
            @PathVariable Long requestId,
            @Valid @RequestBody CreateQuoteRequestDto dto,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(quoteService.submitQuote(requestId, dto, principal.getId()));
    }

    @GetMapping("/requests/{requestId}/quotes")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Compare all quotes submitted for an owned repair request")
    public ResponseEntity<List<QuoteResponse>> listQuotesForRequest(
            @PathVariable Long requestId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(quoteService.listQuotesForRequest(requestId, principal.getId()));
    }

    @PostMapping("/requests/{requestId}/quotes/{quoteId}/accept")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Atomically accept one quote, create the booking, and close competing quotes")
    public ResponseEntity<BookingResponse> acceptQuote(
            @PathVariable Long requestId,
            @PathVariable Long quoteId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(quoteService.acceptQuote(requestId, quoteId, principal.getId()));
    }

    @GetMapping("/quotes/mine")
    @PreAuthorize("hasRole('PROVIDER')")
    @Operation(summary = "List quotes submitted by the authenticated provider")
    public ResponseEntity<PageResponse<QuoteResponse>> listMine(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return ResponseEntity.ok(quoteService.listMine(principal.getId(), pageable));
    }

    @GetMapping("/quotes/{quoteId}")
    @Operation(summary = "View a specific quote (quote author or request owner only)")
    public ResponseEntity<QuoteResponse> getById(
            @PathVariable Long quoteId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(quoteService.getById(quoteId, principal.getId()));
    }

    @PostMapping("/quotes/{quoteId}/withdraw")
    @PreAuthorize("hasRole('PROVIDER')")
    @Operation(summary = "Withdraw a pending quote authored by the authenticated provider")
    public ResponseEntity<QuoteResponse> withdrawQuote(
            @PathVariable Long quoteId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(quoteService.withdrawQuote(quoteId, principal.getId()));
    }
}
