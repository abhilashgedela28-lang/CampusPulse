package com.campuspulse.backend.repository;

import com.campuspulse.backend.entity.CampusPlace;
import com.campuspulse.backend.entity.PlaceCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CampusPlaceRepository extends JpaRepository<CampusPlace, Long> {
    List<CampusPlace> findByCategoryAndActiveTrueOrderByNameAsc(PlaceCategory category);
    List<CampusPlace> findByActiveTrueOrderByNameAsc();
}

