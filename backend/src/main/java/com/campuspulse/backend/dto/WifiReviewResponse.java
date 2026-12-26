package com.campuspulse.backend.dto;

import java.time.Instant;
import java.util.List;

public record WifiReviewResponse(
        Long id,
        Long spotId,
        String spotName,
        String body,
        Integer rating,
        Long authorId,
        String authorName,
        Instant createdAt,
        List<String> imageUrls,
        boolean canDelete
) {
}
