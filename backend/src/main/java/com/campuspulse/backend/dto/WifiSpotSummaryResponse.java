package com.campuspulse.backend.dto;

public record WifiSpotSummaryResponse(
        long spotCount,
        long activeSpotCount,
        long reviewCount,
        long peoplePresent,
        double averageRating
) {
}
