package com.campuspulse.backend.dto;

import com.campuspulse.backend.entity.CashRequestStatus;

import java.time.Instant;

public record CashRequestHistoryResponse(
        Long id,
        CashRequestStatus fromStatus,
        CashRequestStatus toStatus,
        Long changedById,
        String changedByName,
        String changedByEmail,
        String note,
        Instant createdAt
) {
}

