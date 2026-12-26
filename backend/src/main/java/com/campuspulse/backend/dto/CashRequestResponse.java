package com.campuspulse.backend.dto;

import com.campuspulse.backend.entity.CashRequestDirection;
import com.campuspulse.backend.entity.CashRequestStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record CashRequestResponse(
        Long id,
        CashRequestDirection direction,
        BigDecimal amount,
        String purpose,
        String meetupLocation,
        String imageUrl,
        CashRequestStatus status,
        boolean expired,
        Long requesterId,
        String requesterName,
        String requesterEmail,
        Long acceptedById,
        String acceptedByName,
        String acceptedByEmail,
        Instant acceptedAt,
        String acceptNote,
        Instant completedAt,
        Instant cancelledAt,
        Instant expiresAt,
        Instant createdAt,
        Instant updatedAt,
        boolean canEdit,
        boolean canAccept,
        boolean canRelease,
        boolean canComplete,
        boolean canCancel,
        boolean canReopen,
        boolean canDelete
) {
}

