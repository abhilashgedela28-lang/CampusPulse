package com.campuspulse.backend.repository;

import com.campuspulse.backend.entity.PostPhoto;
import com.campuspulse.backend.entity.WifiPost;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PostPhotoRepository extends JpaRepository<PostPhoto, Long> {
    List<PostPhoto> findByPostOrderBySortOrderAsc(WifiPost post);
}
