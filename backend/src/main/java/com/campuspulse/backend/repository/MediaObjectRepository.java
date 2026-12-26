package com.campuspulse.backend.repository;

import com.campuspulse.backend.entity.MediaObject;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MediaObjectRepository extends JpaRepository<MediaObject, Long> {
}
