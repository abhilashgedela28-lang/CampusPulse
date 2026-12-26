package com.campuspulse.backend.repository;

import com.campuspulse.backend.entity.CashRequest;
import com.campuspulse.backend.entity.CashRequestDirection;
import com.campuspulse.backend.entity.CashRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CashRequestRepository extends JpaRepository<CashRequest, Long> {

    @Query("""
            SELECT c FROM CashRequest c
            JOIN FETCH c.requester r
            LEFT JOIN FETCH c.acceptedBy a
            WHERE c.id = :id
            """)
    Optional<CashRequest> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT c FROM CashRequest c
            JOIN FETCH c.requester r
            LEFT JOIN FETCH c.acceptedBy a
            ORDER BY c.createdAt DESC
            """)
    List<CashRequest> findAllWithDetails();

    long countByStatus(CashRequestStatus status);

    long countByDirection(CashRequestDirection direction);
}

