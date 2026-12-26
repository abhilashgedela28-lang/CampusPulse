package com.campuspulse.backend.dto;

import com.campuspulse.backend.entity.LostFoundStatus;

import java.time.Instant;

public record LostFoundHistoryResponse(
        Long id,
        LostFoundStatus fromStatus,
        LostFoundStatus toStatus,
        Long changedById,
        String changedByName,
        String changedByEmail,
        String note,
        Instant createdAt
) {
}

