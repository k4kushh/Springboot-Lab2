package com.homerepair.hub.service;

import com.homerepair.hub.domain.Booking;
import com.homerepair.hub.domain.NotificationType;
import com.homerepair.hub.domain.Quote;
import com.homerepair.hub.domain.QuoteStatus;
import com.homerepair.hub.domain.RepairRequest;
import com.homerepair.hub.domain.RequestStatus;
import com.homerepair.hub.domain.Role;
import com.homerepair.hub.domain.ServiceCategory;
import com.homerepair.hub.domain.User;
import com.homerepair.hub.dto.CreateRepairRequestDto;
import com.homerepair.hub.dto.PageResponse;
import com.homerepair.hub.dto.RepairRequestResponse;
import com.homerepair.hub.exception.ConflictException;
import com.homerepair.hub.exception.ForbiddenException;
import com.homerepair.hub.exception.ResourceNotFoundException;
import com.homerepair.hub.repository.BookingRepository;
import com.homerepair.hub.repository.QuoteRepository;
import com.homerepair.hub.repository.RepairRequestRepository;
import com.homerepair.hub.repository.UserRepository;
import com.homerepair.hub.security.UserPrincipal;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;

@Service
public class RepairRequestService {

    private final RepairRequestRepository repairRequestRepository;
    private final UserRepository userRepository;
    private final QuoteRepository quoteRepository;
    private final BookingRepository bookingRepository;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;

    public RepairRequestService(
            RepairRequestRepository repairRequestRepository,
            UserRepository userRepository,
            QuoteRepository quoteRepository,
            BookingRepository bookingRepository,
            FileStorageService fileStorageService,
            NotificationService notificationService
    ) {
        this.repairRequestRepository = repairRequestRepository;
        this.userRepository = userRepository;
        this.quoteRepository = quoteRepository;
        this.bookingRepository = bookingRepository;
        this.fileStorageService = fileStorageService;
        this.notificationService = notificationService;
    }

    @Transactional
    public RepairRequestResponse create(CreateRepairRequestDto dto, MultipartFile photo, Long customerId) {
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));

        RepairRequest request = new RepairRequest(
                customer,
                dto.title(),
                dto.description(),
                dto.category(),
                dto.area(),
                dto.exactAddress(),
                dto.preferredDate()
        );

        if (photo != null && !photo.isEmpty()) {
            FileStorageService.StoredFile stored = fileStorageService.storeImage(photo);
            request.attachPhoto(stored.storageKey(), stored.originalName(), stored.contentType());
        }

        RepairRequest saved = repairRequestRepository.save(request);
        return RepairRequestResponse.from(saved, true);
    }

    @Transactional
    public RepairRequestResponse uploadPhoto(Long requestId, MultipartFile photo, Long customerId) {
        RepairRequest request = repairRequestRepository.findWithCustomerById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Repair request not found"));
        if (!request.getCustomer().getId().equals(customerId)) {
            throw new ForbiddenException("Only the request owner can upload or replace its photo");
        }
        if (request.getStatus() == RequestStatus.CANCELLED) {
            throw new ConflictException("Cannot attach a photo to a cancelled repair request");
        }

        String oldKey = request.getPhotoStorageKey();
        FileStorageService.StoredFile stored = fileStorageService.storeImage(photo);
        request.attachPhoto(stored.storageKey(), stored.originalName(), stored.contentType());
        repairRequestRepository.save(request);
        fileStorageService.deleteQuietly(oldKey);

        return RepairRequestResponse.from(request, true);
    }

    @Transactional(readOnly = true)
    public PhotoDownload getPhoto(Long requestId, UserPrincipal caller) {
        RepairRequest request = repairRequestRepository.findWithCustomerById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Repair request not found"));

        boolean isOwner = request.getCustomer().getId().equals(caller.getId());
        if (!isOwner && caller.getRole() != Role.PROVIDER) {
            throw new ForbiddenException("You do not have permission to view this request photo");
        }
        if (!request.hasPhoto()) {
            throw new ResourceNotFoundException("No photo has been uploaded for this repair request");
        }

        Resource resource = fileStorageService.loadAsResource(request.getPhotoStorageKey());
        return new PhotoDownload(resource, request.getPhotoContentType(), request.getPhotoOriginalName());
    }

    @Transactional(readOnly = true)
    public PageResponse<RepairRequestResponse> listMine(Long customerId, Pageable pageable) {
        Page<RepairRequest> page = repairRequestRepository.findByCustomerIdOrderByCreatedAtDesc(customerId, pageable);
        return PageResponse.from(page.map(r -> RepairRequestResponse.from(r, true)));
    }

    @Transactional(readOnly = true)
    public PageResponse<RepairRequestResponse> browseOpen(
            ServiceCategory category,
            String area,
            LocalDate dateFrom,
            LocalDate dateTo,
            Pageable pageable
    ) {
        String normalizedArea = (area == null || area.isBlank()) ? null : area.trim();
        Page<RepairRequest> page = repairRequestRepository.searchOpenRequests(
                RequestStatus.OPEN,
                category,
                normalizedArea,
                dateFrom,
                dateTo,
                pageable
        );
        // Never expose exactAddress when providers browse open requests.
        return PageResponse.from(page.map(r -> RepairRequestResponse.from(r, false)));
    }

    @Transactional(readOnly = true)
    public RepairRequestResponse getById(Long requestId, UserPrincipal caller) {
        RepairRequest request = repairRequestRepository.findWithCustomerById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Repair request not found"));

        boolean isOwner = request.getCustomer().getId().equals(caller.getId());
        if (isOwner) {
            return RepairRequestResponse.from(request, true);
        }

        if (caller.getRole() == Role.PROVIDER) {
            boolean isBookedProvider = bookingRepository.findByRepairRequestId(requestId)
                    .map(Booking::getProvider)
                    .map(provider -> provider.getId().equals(caller.getId()))
                    .orElse(false);
            // Share exactAddress strictly with the booked provider; all other providers see null.
            return RepairRequestResponse.from(request, isBookedProvider);
        }

        throw new ForbiddenException("You do not have permission to view another customer's repair request");
    }

    @Transactional
    public RepairRequestResponse cancel(Long requestId, Long customerId) {
        RepairRequest request = repairRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Repair request not found"));

        if (!request.getCustomer().getId().equals(customerId)) {
            throw new ForbiddenException("Only the request owner can cancel this repair request");
        }
        if (request.getStatus() != RequestStatus.OPEN) {
            throw new ConflictException("Only OPEN repair requests can be cancelled (current status: " + request.getStatus() + ")");
        }

        request.markCancelled();

        List<Quote> pendingQuotes = quoteRepository.findByRepairRequestIdAndStatus(requestId, QuoteStatus.PENDING);
        for (Quote quote : pendingQuotes) {
            quote.markRejected();
            notificationService.notify(
                    quote.getProvider(),
                    NotificationType.REQUEST_CANCELLED,
                    "Repair request cancelled",
                    "The customer cancelled \"" + request.getTitle() + "\". Your pending quote has been closed.",
                    "REPAIR_REQUEST",
                    request.getId()
            );
        }

        return RepairRequestResponse.from(request, true);
    }

    public record PhotoDownload(Resource resource, String contentType, String originalFilename) {
    }
}
