package com.campuspulse.backend.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record WifiSpotResponse(
        Long id,
        String name,
        String building,
        String floor,
        String location,
        String description,
        String wifiSsid,
        BigDecimal latitude,
        BigDecimal longitude,
        boolean active,
        double averageRating,
        long reviewCount,
        long peoplePresent,
        Instant createdAt,
        boolean canManage
) {
}
