package com.campuspulse.backend.controller;

import com.campuspulse.backend.dto.*;
import com.campuspulse.backend.service.WifiSpotService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/wifi-spots")
@RequiredArgsConstructor
public class WifiSpotController {

    private final WifiSpotService wifiSpotService;

    @GetMapping
    public ResponseEntity<List<WifiSpotResponse>> list(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean includeInactive,
            Principal principal) {
        return ResponseEntity.ok(wifiSpotService.list(principal.getName(), q, includeInactive));
    }

    @GetMapping("/summary")
    public ResponseEntity<WifiSpotSummaryResponse> summary() {
        return ResponseEntity.ok(wifiSpotService.summary());
    }

    @GetMapping("/{id}")
    public ResponseEntity<WifiSpotResponse> getById(@PathVariable Long id, Principal principal) {
        return ResponseEntity.ok(wifiSpotService.getById(id, principal.getName()));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<WifiSpotResponse> create(
            @Valid @RequestBody WifiSpotCreateRequest request, Principal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(wifiSpotService.createSpot(request, principal.getName()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<WifiSpotResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody WifiSpotCreateRequest request,
            Principal principal) {
        return ResponseEntity.ok(wifiSpotService.updateSpot(id, request, principal.getName()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id, Principal principal) {
        wifiSpotService.deleteSpot(id, principal.getName());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/reviews")
    public ResponseEntity<List<WifiReviewResponse>> reviews(@PathVariable Long id, Principal principal) {
        return ResponseEntity.ok(wifiSpotService.reviews(id, principal.getName()));
    }

    @PostMapping(value = "/{id}/reviews", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<WifiReviewResponse> createReview(
            @PathVariable Long id,
            @RequestParam String body,
            @RequestParam Integer rating,
            @RequestParam(required = false) List<MultipartFile> images,
            Principal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(wifiSpotService.createReview(id, body, rating, images, principal.getName()));
    }

    @DeleteMapping("/reviews/{reviewId}")
    public ResponseEntity<Void> deleteReview(@PathVariable Long reviewId, Principal principal) {
        wifiSpotService.deleteReview(reviewId, principal.getName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/check-in")
    public ResponseEntity<Void> checkIn(@PathVariable Long id, Principal principal) {
        wifiSpotService.checkIn(id, principal.getName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/check-out")
    public ResponseEntity<Void> checkOut(@PathVariable Long id, Principal principal) {
        wifiSpotService.checkOut(id, principal.getName());
        return ResponseEntity.noContent().build();
    }
}
