package com.campuspulse.backend.repository;

import com.campuspulse.backend.entity.CashRequestStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CashRequestStatusHistoryRepository extends JpaRepository<CashRequestStatusHistory, Long> {

    @Query("""
            SELECT h FROM CashRequestStatusHistory h
            JOIN FETCH h.changedBy u
            WHERE h.request.id = :requestId
            ORDER BY h.createdAt DESC, h.id DESC
            """)
    List<CashRequestStatusHistory> findByRequestIdWithUser(@Param("requestId") Long requestId);
}

