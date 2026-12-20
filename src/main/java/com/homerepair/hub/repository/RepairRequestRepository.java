package com.homerepair.hub.repository;

import com.homerepair.hub.domain.RepairRequest;
import com.homerepair.hub.domain.RequestStatus;
import com.homerepair.hub.domain.ServiceCategory;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface RepairRequestRepository extends JpaRepository<RepairRequest, Long> {

    @EntityGraph(attributePaths = "customer")
    Optional<RepairRequest> findWithCustomerById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("SELECT r FROM RepairRequest r JOIN FETCH r.customer WHERE r.id = :id")
    Optional<RepairRequest> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = "customer")
    Page<RepairRequest> findByCustomerIdOrderByCreatedAtDesc(Long customerId, Pageable pageable);

    @EntityGraph(attributePaths = "customer")
    @Query("""
            SELECT r FROM RepairRequest r
            WHERE r.status = :status
              AND (:category IS NULL OR r.category = :category)
              AND (:area IS NULL OR LOWER(r.area) LIKE LOWER(CONCAT('%', :area, '%')))
              AND (:dateFrom IS NULL OR r.preferredDate >= :dateFrom)
              AND (:dateTo IS NULL OR r.preferredDate <= :dateTo)
            ORDER BY r.createdAt DESC
            """)
    Page<RepairRequest> searchOpenRequests(
            @Param("status") RequestStatus status,
            @Param("category") ServiceCategory category,
            @Param("area") String area,
            @Param("dateFrom") LocalDate dateFrom,
            @Param("dateTo") LocalDate dateTo,
            Pageable pageable
    );
}
