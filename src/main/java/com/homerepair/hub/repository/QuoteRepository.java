package com.homerepair.hub.repository;

import com.homerepair.hub.domain.Quote;
import com.homerepair.hub.domain.QuoteStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface QuoteRepository extends JpaRepository<Quote, Long> {

    @EntityGraph(attributePaths = {"repairRequest", "repairRequest.customer", "provider"})
    Optional<Quote> findWithDetailsById(Long id);

    boolean existsByRepairRequestIdAndProviderIdAndStatus(Long repairRequestId, Long providerId, QuoteStatus status);

    @EntityGraph(attributePaths = {"provider", "repairRequest"})
    List<Quote> findByRepairRequestIdOrderByPriceAscProposedDateAsc(Long repairRequestId);

    @EntityGraph(attributePaths = {"repairRequest", "repairRequest.customer", "provider"})
    Page<Quote> findByProviderIdOrderByCreatedAtDesc(Long providerId, Pageable pageable);

    @EntityGraph(attributePaths = {"provider", "repairRequest"})
    @Query("SELECT q FROM Quote q WHERE q.repairRequest.id = :requestId AND q.status = :status AND q.id <> :excludeQuoteId")
    List<Quote> findCompetingQuotes(
            @Param("requestId") Long requestId,
            @Param("status") QuoteStatus status,
            @Param("excludeQuoteId") Long excludeQuoteId
    );

    @EntityGraph(attributePaths = {"provider", "repairRequest"})
    List<Quote> findByRepairRequestIdAndStatus(Long repairRequestId, QuoteStatus status);

    long countByRepairRequestId(Long repairRequestId);
}
