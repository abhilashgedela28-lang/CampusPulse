package com.campuspulse.backend.service;

import com.campuspulse.backend.dto.*;
import com.campuspulse.backend.entity.*;
import com.campuspulse.backend.repository.CashRequestRepository;
import com.campuspulse.backend.repository.CashRequestStatusHistoryRepository;
import com.campuspulse.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class CashRequestService {

    private static final BigDecimal DEFAULT_MAX_AMOUNT = new BigDecimal("500");
    private static final String MAX_AMOUNT_SETTING_KEY = "cash_request_max_amount";
    private static final int DEFAULT_EXPIRY_HOURS = 24;

    private final CashRequestRepository requestRepository;
    private final CashRequestStatusHistoryRepository historyRepository;
    private final UserRepository userRepository;
    private final JdbcTemplate jdbcTemplate;

    @Transactional(readOnly = true)
    public List<CashRequestResponse> list(String currentEmail,
                                          CashRequestDirection direction,
                                          CashRequestStatus status,
                                          String query,
                                          boolean mine,
                                          boolean acceptedByMe,
                                          boolean includeExpired) {
        User currentUser = requireUser(currentEmail);
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        Instant now = Instant.now();

        return requestRepository.findAllWithDetails().stream()
                .filter(c -> direction == null || c.getDirection() == direction)
                .filter(c -> status == null || c.getStatus() == status)
                .filter(c -> !mine || isRequester(c, currentUser))
                .filter(c -> !acceptedByMe || isAcceptor(c, currentUser))
                .filter(c -> includeExpired || !isExpired(c, now))
                .filter(c -> matchesQuery(c, needle))
                .map(c -> toResponse(c, currentUser, now))
                .toList();
    }

    @Transactional(readOnly = true)
    public CashRequestResponse getById(Long id, String currentEmail) {
        User currentUser = requireUser(currentEmail);
        CashRequest request = requireRequest(id);
        return toResponse(request, currentUser, Instant.now());
    }

    @Transactional(readOnly = true)
    public List<CashRequestHistoryResponse> getHistory(Long id) {
        if (!requestRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cash request not found");
        }
        return historyRepository.findByRequestIdWithUser(id).stream()
                .map(this::toHistoryResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CashRequestSummaryResponse summary() {
        return new CashRequestSummaryResponse(
                requestRepository.count(),
                requestRepository.countByStatus(CashRequestStatus.OPEN),
                requestRepository.countByStatus(CashRequestStatus.ACCEPTED),
                requestRepository.countByStatus(CashRequestStatus.COMPLETED),
                requestRepository.countByStatus(CashRequestStatus.CANCELLED),
                requestRepository.countByDirection(CashRequestDirection.UPI_TO_CASH),
                requestRepository.countByDirection(CashRequestDirection.CASH_TO_UPI),
                getMaxAmount()
        );
    }

    @Transactional
    public CashRequestResponse create(CashRequestCreateRequest req, String currentEmail) {
        User requester = requireUser(currentEmail);
        validateAmount(req.amount());
        String imageUrl = normalizeImageUrl(req.imageUrl());
        int expiryHours = req.expiresInHours() != null ? req.expiresInHours() : DEFAULT_EXPIRY_HOURS;
        Instant now = Instant.now();

        CashRequest cashRequest = CashRequest.builder()
                .requester(requester)
                .direction(req.direction())
                .amount(req.amount())
                .purpose(req.purpose().trim())
                .meetupLocation(blankToNull(req.meetupLocation()))
                .imageUrl(imageUrl)
                .status(CashRequestStatus.OPEN)
                .createdAt(now)
                .expiresAt(now.plus(expiryHours, ChronoUnit.HOURS))
                .build();

        cashRequest = requestRepository.save(cashRequest);
        recordHistory(cashRequest, null, CashRequestStatus.OPEN, requester,
                "Posted " + formatDirection(req.direction()) + " request for ₹" + req.amount().stripTrailingZeros().toPlainString());

        return toResponse(cashRequest, requester, now);
    }

    @Transactional
    public CashRequestResponse update(Long id, CashRequestUpdateRequest req, String currentEmail) {
        User currentUser = requireUser(currentEmail);
        CashRequest cashRequest = requireRequest(id);
        requireRequesterOrAdmin(cashRequest, currentUser, "Only the requester or an admin can edit this request");

        if (cashRequest.getStatus() != CashRequestStatus.OPEN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only OPEN requests can be edited (current status: " + cashRequest.getStatus().name() + ")");
        }

        if (req.direction() != null) {
            cashRequest.setDirection(req.direction());
        }
        if (req.amount() != null) {
            validateAmount(req.amount());
            cashRequest.setAmount(req.amount());
        }
        if (req.purpose() != null) {
            String trimmed = req.purpose().trim();
            if (trimmed.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Purpose cannot be blank");
            }
            cashRequest.setPurpose(trimmed);
        }
        if (req.meetupLocation() != null) {
            cashRequest.setMeetupLocation(blankToNull(req.meetupLocation()));
        }
        if (req.imageUrl() != null) {
            cashRequest.setImageUrl(normalizeImageUrl(req.imageUrl()));
        }

        return toResponse(requestRepository.save(cashRequest), currentUser, Instant.now());
    }

    @Transactional
    public CashRequestResponse accept(Long id, String note, String currentEmail) {
        User currentUser = requireUser(currentEmail);
        CashRequest cashRequest = requireRequest(id);
        Instant now = Instant.now();

        if (cashRequest.getStatus() != CashRequestStatus.OPEN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only OPEN requests can be accepted (current status: " + cashRequest.getStatus().name() + ")");
        }
        if (isExpired(cashRequest, now)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This request has expired");
        }
        if (isRequester(cashRequest, currentUser)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "You cannot accept your own request");
        }

        CashRequestStatus previous = cashRequest.getStatus();
        cashRequest.setStatus(CashRequestStatus.ACCEPTED);
        cashRequest.setAcceptedBy(currentUser);
        cashRequest.setAcceptedAt(now);
        cashRequest.setAcceptNote(blankToNull(note));

        requestRepository.save(cashRequest);
        recordHistory(cashRequest, previous, CashRequestStatus.ACCEPTED, currentUser,
                blankToNull(note) != null ? blankToNull(note) : "Request accepted");

        return toResponse(cashRequest, currentUser, now);
    }

    @Transactional
    public CashRequestResponse release(Long id, String note, String currentEmail) {
        User currentUser = requireUser(currentEmail);
        CashRequest cashRequest = requireRequest(id);

        if (cashRequest.getStatus() != CashRequestStatus.ACCEPTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only ACCEPTED requests can be released back to OPEN (current status: " + cashRequest.getStatus().name() + ")");
        }
        if (!isAcceptor(cashRequest, currentUser) && !isRequester(cashRequest, currentUser) && !isAdmin(currentUser)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only the acceptor, requester, or an admin can release this request");
        }

        CashRequestStatus previous = cashRequest.getStatus();
        cashRequest.setStatus(CashRequestStatus.OPEN);
        cashRequest.setAcceptedBy(null);
        cashRequest.setAcceptedAt(null);
        cashRequest.setAcceptNote(null);

        requestRepository.save(cashRequest);
        recordHistory(cashRequest, previous, CashRequestStatus.OPEN, currentUser,
                blankToNull(note) != null ? blankToNull(note) : "Acceptance released");

        return toResponse(cashRequest, currentUser, Instant.now());
    }

    @Transactional
    public CashRequestResponse complete(Long id, String note, String currentEmail) {
        User currentUser = requireUser(currentEmail);
        CashRequest cashRequest = requireRequest(id);

        if (cashRequest.getStatus() != CashRequestStatus.ACCEPTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only ACCEPTED requests can be marked completed (current status: " + cashRequest.getStatus().name() + ")");
        }
        if (!isRequester(cashRequest, currentUser) && !isAcceptor(cashRequest, currentUser) && !isAdmin(currentUser)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only the requester, acceptor, or an admin can complete this request");
        }

        Instant now = Instant.now();
        CashRequestStatus previous = cashRequest.getStatus();
        cashRequest.setStatus(CashRequestStatus.COMPLETED);
        cashRequest.setCompletedAt(now);

        requestRepository.save(cashRequest);
        recordHistory(cashRequest, previous, CashRequestStatus.COMPLETED, currentUser,
                blankToNull(note) != null ? blankToNull(note) : "Exchange marked completed");

        return toResponse(cashRequest, currentUser, now);
    }

    @Transactional
    public CashRequestResponse cancel(Long id, String note, String currentEmail) {
        User currentUser = requireUser(currentEmail);
        CashRequest cashRequest = requireRequest(id);
        requireRequesterOrAdmin(cashRequest, currentUser,
                "Only the requester or an admin can cancel this request");

        if (cashRequest.getStatus() != CashRequestStatus.OPEN && cashRequest.getStatus() != CashRequestStatus.ACCEPTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only OPEN or ACCEPTED requests can be cancelled (current status: " + cashRequest.getStatus().name() + ")");
        }

        Instant now = Instant.now();
        CashRequestStatus previous = cashRequest.getStatus();
        cashRequest.setStatus(CashRequestStatus.CANCELLED);
        cashRequest.setCancelledAt(now);

        requestRepository.save(cashRequest);
        recordHistory(cashRequest, previous, CashRequestStatus.CANCELLED, currentUser,
                blankToNull(note) != null ? blankToNull(note) : "Request cancelled");

        return toResponse(cashRequest, currentUser, now);
    }

    @Transactional
    public CashRequestResponse reopen(Long id, String note, String currentEmail) {
        User currentUser = requireUser(currentEmail);
        CashRequest cashRequest = requireRequest(id);
        requireRequesterOrAdmin(cashRequest, currentUser,
                "Only the requester or an admin can reopen this request");

        if (cashRequest.getStatus() != CashRequestStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only CANCELLED requests can be reopened (current status: " + cashRequest.getStatus().name() + ")");
        }

        Instant now = Instant.now();
        CashRequestStatus previous = cashRequest.getStatus();
        cashRequest.setStatus(CashRequestStatus.OPEN);
        cashRequest.setAcceptedBy(null);
        cashRequest.setAcceptedAt(null);
        cashRequest.setAcceptNote(null);
        cashRequest.setCompletedAt(null);
        cashRequest.setCancelledAt(null);
        if (isExpired(cashRequest, now)) {
            cashRequest.setExpiresAt(now.plus(DEFAULT_EXPIRY_HOURS, ChronoUnit.HOURS));
        }

        requestRepository.save(cashRequest);
        recordHistory(cashRequest, previous, CashRequestStatus.OPEN, currentUser,
                blankToNull(note) != null ? blankToNull(note) : "Request reopened");

        return toResponse(cashRequest, currentUser, now);
    }

    @Transactional
    public CashRequestResponse updateStatus(Long id, CashRequestStatusUpdateRequest req, String currentEmail) {
        CashRequestStatus target = req.status();
        CashRequest existing = requireRequest(id);

        return switch (target) {
            case ACCEPTED -> accept(id, req.note(), currentEmail);
            case COMPLETED -> complete(id, req.note(), currentEmail);
            case CANCELLED -> cancel(id, req.note(), currentEmail);
            case OPEN -> {
                if (existing.getStatus() == CashRequestStatus.ACCEPTED) {
                    yield release(id, req.note(), currentEmail);
                }
                if (existing.getStatus() == CashRequestStatus.CANCELLED) {
                    yield reopen(id, req.note(), currentEmail);
                }
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Cannot transition from " + existing.getStatus().name() + " to OPEN");
            }
        };
    }

    @Transactional
    public void delete(Long id, String currentEmail) {
        User currentUser = requireUser(currentEmail);
        CashRequest cashRequest = requireRequest(id);
        requireRequesterOrAdmin(cashRequest, currentUser,
                "Only the requester or an admin can delete this request");
        requestRepository.delete(cashRequest);
    }

    public BigDecimal getMaxAmount() {
        List<String> values = jdbcTemplate.queryForList(
                "SELECT setting_value::text FROM app_settings WHERE setting_key = ?",
                String.class,
                MAX_AMOUNT_SETTING_KEY
        );
        if (values.isEmpty() || values.get(0) == null) {
            return DEFAULT_MAX_AMOUNT;
        }
        String raw = values.get(0).trim().replace("\"", "");
        try {
            BigDecimal parsed = new BigDecimal(raw);
            return parsed.compareTo(BigDecimal.ZERO) > 0 ? parsed : DEFAULT_MAX_AMOUNT;
        } catch (NumberFormatException ex) {
            return DEFAULT_MAX_AMOUNT;
        }
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Amount must be greater than 0");
        }
        BigDecimal maxAmount = getMaxAmount();
        if (amount.compareTo(maxAmount) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Amount exceeds the maximum allowed limit of ₹" + maxAmount.stripTrailingZeros().toPlainString());
        }
    }

    private void recordHistory(CashRequest request,
                               CashRequestStatus fromStatus,
                               CashRequestStatus toStatus,
                               User actor,
                               String note) {
        CashRequestStatusHistory entry = CashRequestStatusHistory.builder()
                .request(request)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .changedBy(actor)
                .note(note)
                .build();
        historyRepository.save(entry);
    }

    private boolean matchesQuery(CashRequest request, String needle) {
        if (needle.isEmpty()) {
            return true;
        }
        return contains(request.getPurpose(), needle)
                || contains(request.getMeetupLocation(), needle)
                || contains(request.getAmount().toPlainString(), needle)
                || contains(request.getRequester().getFullName(), needle)
                || contains(request.getRequester().getEmail(), needle);
    }

    private boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private boolean isExpired(CashRequest request, Instant now) {
        return request.getStatus() == CashRequestStatus.OPEN
                && request.getExpiresAt() != null
                && !request.getExpiresAt().isAfter(now);
    }

    private User requireUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private CashRequest requireRequest(Long id) {
        return requestRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cash request not found"));
    }

    private void requireRequesterOrAdmin(CashRequest request, User user, String message) {
        if (!isRequester(request, user) && !isAdmin(user)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, message);
        }
    }

    private boolean isRequester(CashRequest request, User user) {
        return request.getRequester().getId().equals(user.getId());
    }

    private boolean isAcceptor(CashRequest request, User user) {
        return request.getAcceptedBy() != null && request.getAcceptedBy().getId().equals(user.getId());
    }

    private boolean isAdmin(User user) {
        return user.getRole() == Role.ADMIN;
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String normalizeImageUrl(String raw) {
        String trimmed = blankToNull(raw);
        if (trimmed == null) {
            return null;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("/")) {
            return trimmed;
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Image URL must start with http://, https://, or /");
    }

    private String formatDirection(CashRequestDirection direction) {
        return direction == CashRequestDirection.UPI_TO_CASH ? "UPI -> Cash" : "Cash -> UPI";
    }

    private CashRequestResponse toResponse(CashRequest request, User currentUser, Instant now) {
        boolean requester = isRequester(request, currentUser);
        boolean acceptor = isAcceptor(request, currentUser);
        boolean admin = isAdmin(currentUser);
        boolean expired = isExpired(request, now);
        CashRequestStatus status = request.getStatus();

        boolean canEdit = (requester || admin) && status == CashRequestStatus.OPEN;
        boolean canAccept = status == CashRequestStatus.OPEN && !requester && !expired;
        boolean canRelease = status == CashRequestStatus.ACCEPTED && (acceptor || requester || admin);
        boolean canComplete = status == CashRequestStatus.ACCEPTED && (requester || acceptor || admin);
        boolean canCancel = (requester || admin) && (status == CashRequestStatus.OPEN || status == CashRequestStatus.ACCEPTED);
        boolean canReopen = (requester || admin) && status == CashRequestStatus.CANCELLED;
        boolean canDelete = requester || admin;

        return new CashRequestResponse(
                request.getId(),
                request.getDirection(),
                request.getAmount(),
                request.getPurpose(),
                request.getMeetupLocation(),
                request.getImageUrl(),
                status,
                expired,
                request.getRequester().getId(),
                request.getRequester().getFullName(),
                request.getRequester().getEmail(),
                request.getAcceptedBy() != null ? request.getAcceptedBy().getId() : null,
                request.getAcceptedBy() != null ? request.getAcceptedBy().getFullName() : null,
                request.getAcceptedBy() != null ? request.getAcceptedBy().getEmail() : null,
                request.getAcceptedAt(),
                request.getAcceptNote(),
                request.getCompletedAt(),
                request.getCancelledAt(),
                request.getExpiresAt(),
                request.getCreatedAt(),
                request.getUpdatedAt(),
                canEdit,
                canAccept,
                canRelease,
                canComplete,
                canCancel,
                canReopen,
                canDelete
        );
    }

    private CashRequestHistoryResponse toHistoryResponse(CashRequestStatusHistory h) {
        return new CashRequestHistoryResponse(
                h.getId(),
                h.getFromStatus(),
                h.getToStatus(),
                h.getChangedBy().getId(),
                h.getChangedBy().getFullName(),
                h.getChangedBy().getEmail(),
                h.getNote(),
                h.getCreatedAt()
        );
    }
}

