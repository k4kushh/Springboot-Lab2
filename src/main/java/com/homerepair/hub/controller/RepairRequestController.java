package com.homerepair.hub.controller;

import com.homerepair.hub.domain.ServiceCategory;
import com.homerepair.hub.dto.CreateRepairRequestDto;
import com.homerepair.hub.dto.PageResponse;
import com.homerepair.hub.dto.RepairRequestResponse;
import com.homerepair.hub.security.UserPrincipal;
import com.homerepair.hub.service.RepairRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/requests")
@Tag(name = "Repair Requests", description = "Post repair jobs, upload photos, filter open requests, and cancel open requests")
public class RepairRequestController {

    private final RepairRequestService repairRequestService;

    public RepairRequestController(RepairRequestService repairRequestService) {
        this.repairRequestService = repairRequestService;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Create a new repair request (JSON)")
    public ResponseEntity<RepairRequestResponse> create(
            @Valid @RequestBody CreateRepairRequestDto dto,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(repairRequestService.create(dto, null, principal.getId()));
    }

    @PostMapping(value = "/with-photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Create a new repair request with an optional photo upload")
    public ResponseEntity<RepairRequestResponse> createWithPhoto(
            @Valid @RequestPart("data") CreateRepairRequestDto dto,
            @RequestPart(value = "photo", required = false) MultipartFile photo,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(repairRequestService.create(dto, photo, principal.getId()));
    }

    @PostMapping(value = "/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Upload or replace the photo for an owned repair request")
    public ResponseEntity<RepairRequestResponse> uploadPhoto(
            @PathVariable Long id,
            @RequestPart("photo") MultipartFile photo,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(repairRequestService.uploadPhoto(id, photo, principal.getId()));
    }

    @GetMapping("/{id}/photo")
    @Operation(summary = "Download the photo attached to a repair request")
    public ResponseEntity<Resource> getPhoto(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        RepairRequestService.PhotoDownload download = repairRequestService.getPhoto(id, principal);
        MediaType mediaType = MediaType.parseMediaType(download.contentType());
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + download.originalFilename() + "\"")
                .body(download.resource());
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "List the authenticated customer's repair requests")
    public ResponseEntity<PageResponse<RepairRequestResponse>> listMine(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return ResponseEntity.ok(repairRequestService.listMine(principal.getId(), pageable));
    }

    @GetMapping("/open")
    @PreAuthorize("hasRole('PROVIDER')")
    @Operation(summary = "Browse and filter open repair requests (exact address is always withheld)")
    public ResponseEntity<PageResponse<RepairRequestResponse>> browseOpen(
            @RequestParam(required = false) ServiceCategory category,
            @RequestParam(required = false) String area,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return ResponseEntity.ok(repairRequestService.browseOpen(category, area, dateFrom, dateTo, pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get repair request details (exact address visible only to owner and booked provider)")
    public ResponseEntity<RepairRequestResponse> getById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(repairRequestService.getById(id, principal));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Cancel an open repair request and close all pending quotes")
    public ResponseEntity<RepairRequestResponse> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(repairRequestService.cancel(id, principal.getId()));
    }
}
