package com.campuspulse.backend.controller;

import com.campuspulse.backend.dto.*;
import com.campuspulse.backend.entity.LostFoundStatus;
import com.campuspulse.backend.entity.LostFoundType;
import com.campuspulse.backend.service.LostFoundService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/lost-found")
@RequiredArgsConstructor
public class LostFoundController {

    private final LostFoundService lostFoundService;

    @GetMapping
    public ResponseEntity<List<LostFoundResponse>> list(
            @RequestParam(required = false) LostFoundType type,
            @RequestParam(required = false) LostFoundStatus status,
            @RequestParam(required = false) Long placeId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(defaultValue = "false") boolean claimedByMe,
            Principal principal) {
        return ResponseEntity.ok(
                lostFoundService.list(principal.getName(), type, status, placeId, q, mine, claimedByMe));
    }

    @GetMapping("/summary")
    public ResponseEntity<LostFoundSummaryResponse> summary() {
        return ResponseEntity.ok(lostFoundService.summary());
    }

    @GetMapping("/{id}")
    public ResponseEntity<LostFoundResponse> getById(@PathVariable Long id, Principal principal) {
        return ResponseEntity.ok(lostFoundService.getById(id, principal.getName()));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<LostFoundHistoryResponse>> getHistory(@PathVariable Long id) {
        return ResponseEntity.ok(lostFoundService.getHistory(id));
    }

    @PostMapping
    public ResponseEntity<LostFoundResponse> create(
            @Valid @RequestBody LostFoundCreateRequest request,
            Principal principal) {
        LostFoundResponse created = lostFoundService.create(request, principal.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<LostFoundResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody LostFoundUpdateRequest request,
            Principal principal) {
        return ResponseEntity.ok(lostFoundService.update(id, request, principal.getName()));
    }

    @PostMapping("/{id}/claim")
    public ResponseEntity<LostFoundResponse> claim(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) LostFoundStatusActionRequest request,
            Principal principal) {
        String note = request != null ? request.note() : null;
        return ResponseEntity.ok(lostFoundService.claim(id, note, principal.getName()));
    }

    @PostMapping("/{id}/release")
    public ResponseEntity<LostFoundResponse> release(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) LostFoundStatusActionRequest request,
            Principal principal) {
        String note = request != null ? request.note() : null;
        return ResponseEntity.ok(lostFoundService.release(id, note, principal.getName()));
    }

    @PostMapping("/{id}/return")
    public ResponseEntity<LostFoundResponse> markReturned(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) LostFoundStatusActionRequest request,
            Principal principal) {
        String note = request != null ? request.note() : null;
        return ResponseEntity.ok(lostFoundService.markReturned(id, note, principal.getName()));
    }

    @PostMapping("/{id}/close")
    public ResponseEntity<LostFoundResponse> close(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) LostFoundStatusActionRequest request,
            Principal principal) {
        String note = request != null ? request.note() : null;
        return ResponseEntity.ok(lostFoundService.close(id, note, principal.getName()));
    }

    @PostMapping("/{id}/reopen")
    public ResponseEntity<LostFoundResponse> reopen(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) LostFoundStatusActionRequest request,
            Principal principal) {
        String note = request != null ? request.note() : null;
        return ResponseEntity.ok(lostFoundService.reopen(id, note, principal.getName()));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<LostFoundResponse> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody LostFoundStatusUpdateRequest request,
            Principal principal) {
        return ResponseEntity.ok(lostFoundService.updateStatus(id, request, principal.getName()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, Principal principal) {
        lostFoundService.delete(id, principal.getName());
        return ResponseEntity.noContent().build();
    }
}

