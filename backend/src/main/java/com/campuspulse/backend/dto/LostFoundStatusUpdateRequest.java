package com.campuspulse.backend.dto;

import com.campuspulse.backend.entity.LostFoundStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LostFoundStatusUpdateRequest(
        @NotNull(message = "Target status is required") LostFoundStatus status,
        @Size(max = 300) String note
) {
}

