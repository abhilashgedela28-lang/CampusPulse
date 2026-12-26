package com.campuspulse.backend.controller;

import com.campuspulse.backend.dto.*;
import com.campuspulse.backend.entity.CashRequestDirection;
import com.campuspulse.backend.entity.CashRequestStatus;
import com.campuspulse.backend.service.CashRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/cash-requests")
@RequiredArgsConstructor
public class CashRequestController {

    private final CashRequestService cashRequestService;

    @GetMapping
    public ResponseEntity<List<CashRequestResponse>> list(
            @RequestParam(required = false) CashRequestDirection direction,
            @RequestParam(required = false) CashRequestStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(defaultValue = "false") boolean acceptedByMe,
            @RequestParam(defaultValue = "true") boolean includeExpired,
            Principal principal) {
        return ResponseEntity.ok(
                cashRequestService.list(principal.getName(), direction, status, q, mine, acceptedByMe, includeExpired));
    }

    @GetMapping("/summary")
    public ResponseEntity<CashRequestSummaryResponse> summary() {
        return ResponseEntity.ok(cashRequestService.summary());
    }

    @GetMapping("/{id}")
    public ResponseEntity<CashRequestResponse> getById(@PathVariable Long id, Principal principal) {
        return ResponseEntity.ok(cashRequestService.getById(id, principal.getName()));
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<List<CashRequestHistoryResponse>> getHistory(@PathVariable Long id) {
        return ResponseEntity.ok(cashRequestService.getHistory(id));
    }

    @PostMapping
    public ResponseEntity<CashRequestResponse> create(
            @Valid @RequestBody CashRequestCreateRequest request,
            Principal principal) {
        CashRequestResponse created = cashRequestService.create(request, principal.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<CashRequestResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody CashRequestUpdateRequest request,
            Principal principal) {
        return ResponseEntity.ok(cashRequestService.update(id, request, principal.getName()));
    }

    @PostMapping("/{id}/accept")
    public ResponseEntity<CashRequestResponse> accept(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CashRequestStatusActionRequest request,
            Principal principal) {
        String note = request != null ? request.note() : null;
        return ResponseEntity.ok(cashRequestService.accept(id, note, principal.getName()));
    }

    @PostMapping("/{id}/release")
    public ResponseEntity<CashRequestResponse> release(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CashRequestStatusActionRequest request,
            Principal principal) {
        String note = request != null ? request.note() : null;
        return ResponseEntity.ok(cashRequestService.release(id, note, principal.getName()));
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<CashRequestResponse> complete(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CashRequestStatusActionRequest request,
            Principal principal) {
        String note = request != null ? request.note() : null;
        return ResponseEntity.ok(cashRequestService.complete(id, note, principal.getName()));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<CashRequestResponse> cancel(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CashRequestStatusActionRequest request,
            Principal principal) {
        String note = request != null ? request.note() : null;
        return ResponseEntity.ok(cashRequestService.cancel(id, note, principal.getName()));
    }

    @PostMapping("/{id}/reopen")
    public ResponseEntity<CashRequestResponse> reopen(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CashRequestStatusActionRequest request,
            Principal principal) {
        String note = request != null ? request.note() : null;
        return ResponseEntity.ok(cashRequestService.reopen(id, note, principal.getName()));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<CashRequestResponse> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody CashRequestStatusUpdateRequest request,
            Principal principal) {
        return ResponseEntity.ok(cashRequestService.updateStatus(id, request, principal.getName()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, Principal principal) {
        cashRequestService.delete(id, principal.getName());
        return ResponseEntity.noContent().build();
    }
}

