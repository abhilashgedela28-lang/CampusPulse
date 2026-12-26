package com.campuspulse.backend.dto;

import com.campuspulse.backend.entity.LostFoundStatus;
import com.campuspulse.backend.entity.LostFoundType;

import java.time.Instant;

public record LostFoundResponse(
        Long id,
        LostFoundType itemType,
        String title,
        String description,
        Long placeId,
        String placeName,
        String locationText,
        String imageUrl,
        Instant occurredAt,
        LostFoundStatus status,
        Long reporterId,
        String reporterName,
        String reporterEmail,
        Long claimedById,
        String claimedByName,
        String claimedByEmail,
        Instant claimedAt,
        String claimNote,
        Instant returnedAt,
        Instant closedAt,
        Instant createdAt,
        Instant updatedAt,
        boolean canEdit,
        boolean canClaim,
        boolean canRelease,
        boolean canReturn,
        boolean canClose,
        boolean canReopen,
        boolean canDelete
) {
}

