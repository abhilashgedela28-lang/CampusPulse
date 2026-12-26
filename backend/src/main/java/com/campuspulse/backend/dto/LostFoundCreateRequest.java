package com.campuspulse.backend.dto;

import com.campuspulse.backend.entity.LostFoundType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record LostFoundCreateRequest(
        @NotNull(message = "Item type is required (LOST or FOUND)") LostFoundType itemType,
        @NotBlank(message = "Title is required") @Size(max = 120) String title,
        @Size(max = 2000) String description,
        Long placeId,
        @Size(max = 160) String locationText,
        @Size(max = 1000) String imageUrl,
        Instant occurredAt
) {
}

