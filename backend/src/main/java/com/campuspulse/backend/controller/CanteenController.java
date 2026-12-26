package com.campuspulse.backend.controller;

import com.campuspulse.backend.dto.CanteenCreateRequest;
import com.campuspulse.backend.dto.CanteenResponse;
import com.campuspulse.backend.dto.CanteenSummaryResponse;
import com.campuspulse.backend.dto.CanteenUpdateRequest;
import com.campuspulse.backend.service.CanteenService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/canteens")
@RequiredArgsConstructor
public class CanteenController {

    private final CanteenService canteenService;

    @GetMapping
    public ResponseEntity<List<CanteenResponse>> list(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean includeInactive,
            Principal principal) {
        return ResponseEntity.ok(canteenService.list(principal.getName(), q, includeInactive));
    }

    @GetMapping("/summary")
    public ResponseEntity<CanteenSummaryResponse> summary() {
        return ResponseEntity.ok(canteenService.summary());
    }

    @GetMapping("/{id}")
    public ResponseEntity<CanteenResponse> getById(@PathVariable Long id, Principal principal) {
        return ResponseEntity.ok(canteenService.getById(id, principal.getName()));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CanteenResponse> create(
            @Valid @RequestBody CanteenCreateRequest request,
            Principal principal) {
        CanteenResponse created = canteenService.create(request, principal.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CanteenResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody CanteenUpdateRequest request,
            Principal principal) {
        return ResponseEntity.ok(canteenService.update(id, request, principal.getName()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id, Principal principal) {
        canteenService.delete(id, principal.getName());
        return ResponseEntity.noContent().build();
    }
}
