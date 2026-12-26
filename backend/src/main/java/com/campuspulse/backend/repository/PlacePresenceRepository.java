package com.campuspulse.backend.repository;

import com.campuspulse.backend.entity.PlacePresence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;

public interface PlacePresenceRepository extends JpaRepository<PlacePresence, Long> {
    long countByPlaceIdAndLastSeenAtAfter(Long placeId, Instant threshold);
    void deleteByUserIdAndPlaceId(Long userId, Long placeId);
}
