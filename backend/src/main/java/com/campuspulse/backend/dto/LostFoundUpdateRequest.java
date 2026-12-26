package com.campuspulse.backend.dto;

import com.campuspulse.backend.entity.LostFoundType;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record LostFoundUpdateRequest(
        LostFoundType itemType,
        @Size(max = 120) String title,
        @Size(max = 2000) String description,
        Long placeId,
        Boolean clearPlace,
        @Size(max = 160) String locationText,
        @Size(max = 1000) String imageUrl,
        Instant occurredAt
) {
}

