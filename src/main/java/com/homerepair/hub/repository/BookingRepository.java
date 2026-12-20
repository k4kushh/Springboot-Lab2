package com.homerepair.hub.repository;

import com.homerepair.hub.domain.Booking;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @EntityGraph(attributePaths = {"repairRequest", "acceptedQuote", "customer", "provider"})
    Optional<Booking> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"provider"})
    Optional<Booking> findByRepairRequestId(Long repairRequestId);

    boolean existsByRepairRequestId(Long repairRequestId);

    @EntityGraph(attributePaths = {"repairRequest", "acceptedQuote", "customer", "provider"})
    Page<Booking> findByCustomerIdOrProviderIdOrderByCreatedAtDesc(Long customerId, Long providerId, Pageable pageable);
}
