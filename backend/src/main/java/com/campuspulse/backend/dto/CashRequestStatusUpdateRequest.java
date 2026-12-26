package com.campuspulse.backend.dto;

import com.campuspulse.backend.entity.CashRequestStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CashRequestStatusUpdateRequest(
        @NotNull(message = "Target status is required") CashRequestStatus status,
        @Size(max = 300) String note
) {
}

