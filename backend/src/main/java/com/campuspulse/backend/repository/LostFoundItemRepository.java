package com.campuspulse.backend.repository;

import com.campuspulse.backend.entity.LostFoundItem;
import com.campuspulse.backend.entity.LostFoundStatus;
import com.campuspulse.backend.entity.LostFoundType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LostFoundItemRepository extends JpaRepository<LostFoundItem, Long> {

    @Query("""
            SELECT i FROM LostFoundItem i
            JOIN FETCH i.reporter r
            LEFT JOIN FETCH i.claimedBy c
            LEFT JOIN FETCH i.place p
            WHERE i.id = :id
            """)
    Optional<LostFoundItem> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT i FROM LostFoundItem i
            JOIN FETCH i.reporter r
            LEFT JOIN FETCH i.claimedBy c
            LEFT JOIN FETCH i.place p
            ORDER BY i.createdAt DESC
            """)
    List<LostFoundItem> findAllWithDetails();

    long countByStatus(LostFoundStatus status);

    long countByItemType(LostFoundType itemType);
}

