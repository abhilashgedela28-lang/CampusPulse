package com.campuspulse.backend.repository;

import com.campuspulse.backend.entity.PostKind;
import com.campuspulse.backend.entity.WifiPost;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WifiPostRepository extends JpaRepository<WifiPost, Long> {
    List<WifiPost> findByKindAndDeletedFalseAndPlaceIdOrderByCreatedAtDesc(PostKind kind, Long placeId);
    List<WifiPost> findByKindAndDeletedFalseOrderByCreatedAtDesc(PostKind kind);
}
