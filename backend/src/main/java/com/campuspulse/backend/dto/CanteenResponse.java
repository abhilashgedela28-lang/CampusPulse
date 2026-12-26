package com.campuspulse.backend.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record CanteenResponse(
        Long id,
        String name,
        String building,
        String floor,
        String location,
        String description,
        BigDecimal latitude,
        BigDecimal longitude,
        Integer capacity,
        Integer radiusM,
        boolean active,
        Instant createdAt,
        boolean canEdit,
        boolean canDelete
) {
}
