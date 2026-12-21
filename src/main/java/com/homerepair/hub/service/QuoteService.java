package com.homerepair.hub.service;

import com.homerepair.hub.domain.Booking;
import com.homerepair.hub.domain.NotificationType;
import com.homerepair.hub.domain.Quote;
import com.homerepair.hub.domain.QuoteStatus;
import com.homerepair.hub.domain.RepairRequest;
import com.homerepair.hub.domain.RequestStatus;
import com.homerepair.hub.domain.User;
import com.homerepair.hub.dto.BookingResponse;
import com.homerepair.hub.dto.CreateQuoteRequestDto;
import com.homerepair.hub.dto.PageResponse;
import com.homerepair.hub.dto.QuoteResponse;
import com.homerepair.hub.exception.ConflictException;
import com.homerepair.hub.exception.ForbiddenException;
import com.homerepair.hub.exception.ResourceNotFoundException;
import com.homerepair.hub.repository.BookingRepository;
import com.homerepair.hub.repository.QuoteRepository;
import com.homerepair.hub.repository.RepairRequestRepository;
import com.homerepair.hub.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class QuoteService {

    private final QuoteRepository quoteRepository;
    private final RepairRequestRepository repairRequestRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public QuoteService(
            QuoteRepository quoteRepository,
            RepairRequestRepository repairRequestRepository,
            BookingRepository bookingRepository,
            UserRepository userRepository,
            NotificationService notificationService
    ) {
        this.quoteRepository = quoteRepository;
        this.repairRequestRepository = repairRequestRepository;
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public QuoteResponse submitQuote(Long requestId, CreateQuoteRequestDto dto, Long providerId) {
        RepairRequest request = repairRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Repair request not found"));

        if (request.getStatus() != RequestStatus.OPEN) {
            throw new ConflictException("Quotes can only be submitted for OPEN requests (current status: " + request.getStatus() + ")");
        }

        if (quoteRepository.existsByRepairRequestIdAndProviderIdAndStatus(requestId, providerId, QuoteStatus.PENDING)) {
            throw new ConflictException("You already have an active quote on this repair request");
        }

        User provider = userRepository.findById(providerId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider not found"));

        Quote quote = new Quote(request, provider, dto.price(), dto.proposedDate(), dto.message());
        Quote saved = quoteRepository.save(quote);

        notificationService.notify(
                request.getCustomer(),
                NotificationType.QUOTE_RECEIVED,
                "New quote received",
                provider.getFullName() + " quoted $" + saved.getPrice() + " for \"" + request.getTitle() + "\".",
                "QUOTE",
                saved.getId()
        );

        return QuoteResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<QuoteResponse> listQuotesForRequest(Long requestId, Long customerId) {
        RepairRequest request = repairRequestRepository.findWithCustomerById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Repair request not found"));
        if (!request.getCustomer().getId().equals(customerId)) {
            throw new ForbiddenException("Only the request owner can compare quotes on this request");
        }
        return quoteRepository.findByRepairRequestIdOrderByPriceAscProposedDateAsc(requestId)
                .stream()
                .map(QuoteResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<QuoteResponse> listMine(Long providerId, Pageable pageable) {
        Page<Quote> page = quoteRepository.findByProviderIdOrderByCreatedAtDesc(providerId, pageable);
        return PageResponse.from(page.map(QuoteResponse::from));
    }

    @Transactional(readOnly = true)
    public QuoteResponse getById(Long quoteId, Long callerId) {
        Quote quote = quoteRepository.findWithDetailsById(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Quote not found"));
        boolean isQuoteProvider = quote.getProvider().getId().equals(callerId);
        boolean isRequestOwner = quote.getRepairRequest().getCustomer().getId().equals(callerId);
        if (!isQuoteProvider && !isRequestOwner) {
            throw new ForbiddenException("You do not have permission to view this quote");
        }
        return QuoteResponse.from(quote);
    }

    @Transactional
    public QuoteResponse withdrawQuote(Long quoteId, Long providerId) {
        Quote quote = quoteRepository.findWithDetailsById(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Quote not found"));

        if (!quote.getProvider().getId().equals(providerId)) {
            throw new ForbiddenException("Only the quote author can withdraw this quote");
        }
        if (quote.getStatus() != QuoteStatus.PENDING) {
            throw new ConflictException("Only PENDING quotes can be withdrawn (current status: " + quote.getStatus() + ")");
        }

        quote.markWithdrawn();
        return QuoteResponse.from(quote);
    }

    @Transactional
    public BookingResponse acceptQuote(Long requestId, Long quoteId, Long customerId) {
        // Lock the request row first so concurrent accepts, quotes, and cancels serialize safely.
        RepairRequest request = repairRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Repair request not found"));

        if (!request.getCustomer().getId().equals(customerId)) {
            throw new ForbiddenException("Only the request owner can accept a quote for this request");
        }
        if (request.getStatus() != RequestStatus.OPEN) {
            throw new ConflictException("This repair request is no longer OPEN (current status: " + request.getStatus() + ")");
        }
        if (bookingRepository.existsByRepairRequestId(requestId)) {
            throw new ConflictException("A booking already exists for this repair request");
        }

        Quote selectedQuote = quoteRepository.findWithDetailsById(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Quote not found"));

        if (!selectedQuote.getRepairRequest().getId().equals(requestId)) {
            throw new ConflictException("The specified quote does not belong to this repair request");
        }
        if (selectedQuote.getStatus() != QuoteStatus.PENDING) {
            throw new ConflictException("Only a PENDING quote can be accepted (current status: " + selectedQuote.getStatus() + ")");
        }

        selectedQuote.markAccepted();
        request.markBooked();

        Booking booking = new Booking(request, selectedQuote, request.getCustomer(), selectedQuote.getProvider());
        Booking savedBooking = bookingRepository.saveAndFlush(booking);

        List<Quote> competingQuotes = quoteRepository.findCompetingQuotes(requestId, QuoteStatus.PENDING, selectedQuote.getId());
        for (Quote other : competingQuotes) {
            other.markRejected();
            notificationService.notify(
                    other.getProvider(),
                    NotificationType.QUOTE_REJECTED,
                    "Quote closed",
                    "Another quote was accepted for \"" + request.getTitle() + "\".",
                    "QUOTE",
                    other.getId()
            );
        }

        notificationService.notify(
                selectedQuote.getProvider(),
                NotificationType.QUOTE_ACCEPTED,
                "Quote accepted!",
                "Your quote of $" + selectedQuote.getPrice() + " for \"" + request.getTitle() + "\" was accepted. Booking #" + savedBooking.getId() + " is scheduled for " + savedBooking.getAgreedDate() + ".",
                "BOOKING",
                savedBooking.getId()
        );

        return BookingResponse.from(savedBooking);
    }
}
