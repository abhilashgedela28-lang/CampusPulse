package com.campuspulse.backend.repository;

import com.campuspulse.backend.entity.LostFoundStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface LostFoundStatusHistoryRepository extends JpaRepository<LostFoundStatusHistory, Long> {

    @Query("""
            SELECT h FROM LostFoundStatusHistory h
            JOIN FETCH h.changedBy u
            WHERE h.item.id = :itemId
            ORDER BY h.createdAt DESC, h.id DESC
            """)
    List<LostFoundStatusHistory> findByItemIdWithUser(@Param("itemId") Long itemId);
}

