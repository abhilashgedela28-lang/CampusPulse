package com.campuspulse.backend.dto;

public record LostFoundSummaryResponse(
        long total,
        long open,
        long claimed,
        long returned,
        long closed,
        long lost,
        long found
) {
}

