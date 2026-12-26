package com.campuspulse.backend.dto;

public record CanteenSummaryResponse(
        long canteenCount,
        long totalCapacity,
        long activeCanteenCount
) {
}
