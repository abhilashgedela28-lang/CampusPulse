package com.campuspulse.backend.service;

import com.campuspulse.backend.dto.*;
import com.campuspulse.backend.entity.*;
import com.campuspulse.backend.repository.CampusPlaceRepository;
import com.campuspulse.backend.repository.LostFoundItemRepository;
import com.campuspulse.backend.repository.LostFoundStatusHistoryRepository;
import com.campuspulse.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class LostFoundService {

    private final LostFoundItemRepository itemRepository;
    private final LostFoundStatusHistoryRepository historyRepository;
    private final CampusPlaceRepository placeRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<LostFoundResponse> list(String currentEmail,
                                        LostFoundType type,
                                        LostFoundStatus status,
                                        Long placeId,
                                        String query,
                                        boolean mine,
                                        boolean claimedByMe) {
        User currentUser = requireUser(currentEmail);
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);

        return itemRepository.findAllWithDetails().stream()
                .filter(i -> type == null || i.getItemType() == type)
                .filter(i -> status == null || i.getStatus() == status)
                .filter(i -> placeId == null || (i.getPlace() != null && placeId.equals(i.getPlace().getId())))
                .filter(i -> !mine || i.getReporter().getId().equals(currentUser.getId()))
                .filter(i -> !claimedByMe || (i.getClaimedBy() != null && i.getClaimedBy().getId().equals(currentUser.getId())))
                .filter(i -> matchesQuery(i, needle))
                .map(i -> toResponse(i, currentUser))
                .toList();
    }

    @Transactional(readOnly = true)
    public LostFoundResponse getById(Long id, String currentEmail) {
        User currentUser = requireUser(currentEmail);
        LostFoundItem item = requireItem(id);
        return toResponse(item, currentUser);
    }

    @Transactional(readOnly = true)
    public List<LostFoundHistoryResponse> getHistory(Long id) {
        if (!itemRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Lost/found item not found");
        }
        return historyRepository.findByItemIdWithUser(id).stream()
                .map(this::toHistoryResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public LostFoundSummaryResponse summary() {
        return new LostFoundSummaryResponse(
                itemRepository.count(),
                itemRepository.countByStatus(LostFoundStatus.OPEN),
                itemRepository.countByStatus(LostFoundStatus.CLAIMED),
                itemRepository.countByStatus(LostFoundStatus.RETURNED),
                itemRepository.countByStatus(LostFoundStatus.CLOSED),
                itemRepository.countByItemType(LostFoundType.LOST),
                itemRepository.countByItemType(LostFoundType.FOUND)
        );
    }

    @Transactional
    public LostFoundResponse create(LostFoundCreateRequest req, String currentEmail) {
        User reporter = requireUser(currentEmail);
        CampusPlace place = resolvePlace(req.placeId());
        String imageUrl = normalizeImageUrl(req.imageUrl());

        LostFoundItem item = LostFoundItem.builder()
                .reporter(reporter)
                .place(place)
                .locationText(blankToNull(req.locationText()))
                .itemType(req.itemType())
                .title(req.title().trim())
                .description(blankToNull(req.description()))
                .imageUrl(imageUrl)
                .occurredAt(req.occurredAt() != null ? req.occurredAt() : Instant.now())
                .status(LostFoundStatus.OPEN)
                .build();

        item = itemRepository.save(item);
        recordHistory(item, null, LostFoundStatus.OPEN, reporter,
                "Reported as " + req.itemType().name());

        return toResponse(item, reporter);
    }

    @Transactional
    public LostFoundResponse update(Long id, LostFoundUpdateRequest req, String currentEmail) {
        User currentUser = requireUser(currentEmail);
        LostFoundItem item = requireItem(id);
        requireReporterOrAdmin(item, currentUser, "Only the reporter or an admin can edit this item");

        if (item.getStatus() == LostFoundStatus.RETURNED || item.getStatus() == LostFoundStatus.CLOSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot edit an item once it is " + item.getStatus().name());
        }

        if (req.itemType() != null) {
            item.setItemType(req.itemType());
        }
        if (req.title() != null) {
            String trimmed = req.title().trim();
            if (trimmed.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Title cannot be blank");
            }
            item.setTitle(trimmed);
        }
        if (req.description() != null) {
            item.setDescription(blankToNull(req.description()));
        }
        if (Boolean.TRUE.equals(req.clearPlace())) {
            item.setPlace(null);
        } else if (req.placeId() != null) {
            item.setPlace(resolvePlace(req.placeId()));
        }
        if (req.locationText() != null) {
            item.setLocationText(blankToNull(req.locationText()));
        }
        if (req.imageUrl() != null) {
            item.setImageUrl(normalizeImageUrl(req.imageUrl()));
        }
        if (req.occurredAt() != null) {
            item.setOccurredAt(req.occurredAt());
        }

        return toResponse(itemRepository.save(item), currentUser);
    }

    @Transactional
    public LostFoundResponse claim(Long id, String note, String currentEmail) {
        User currentUser = requireUser(currentEmail);
        LostFoundItem item = requireItem(id);

        if (item.getStatus() != LostFoundStatus.OPEN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only OPEN items can be claimed (current status: " + item.getStatus().name() + ")");
        }
        if (isReporter(item, currentUser)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "You cannot claim your own report");
        }

        LostFoundStatus previous = item.getStatus();
        item.setStatus(LostFoundStatus.CLAIMED);
        item.setClaimedBy(currentUser);
        item.setClaimedAt(Instant.now());
        item.setClaimNote(blankToNull(note));

        itemRepository.save(item);
        recordHistory(item, previous, LostFoundStatus.CLAIMED, currentUser,
                blankToNull(note) != null ? blankToNull(note) : "Item claimed");

        return toResponse(item, currentUser);
    }

    @Transactional
    public LostFoundResponse release(Long id, String note, String currentEmail) {
        User currentUser = requireUser(currentEmail);
        LostFoundItem item = requireItem(id);

        if (item.getStatus() != LostFoundStatus.CLAIMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only CLAIMED items can be released back to OPEN (current status: " + item.getStatus().name() + ")");
        }
        if (!isClaimer(item, currentUser) && !isReporter(item, currentUser) && !isAdmin(currentUser)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only the claimer, reporter, or an admin can release this claim");
        }

        LostFoundStatus previous = item.getStatus();
        item.setStatus(LostFoundStatus.OPEN);
        item.setClaimedBy(null);
        item.setClaimedAt(null);
        item.setClaimNote(null);

        itemRepository.save(item);
        recordHistory(item, previous, LostFoundStatus.OPEN, currentUser,
                blankToNull(note) != null ? blankToNull(note) : "Claim released");

        return toResponse(item, currentUser);
    }

    @Transactional
    public LostFoundResponse markReturned(Long id, String note, String currentEmail) {
        User currentUser = requireUser(currentEmail);
        LostFoundItem item = requireItem(id);
        requireReporterOrAdmin(item, currentUser,
                "Only the reporter or an admin can mark this item as returned");

        if (item.getStatus() != LostFoundStatus.OPEN && item.getStatus() != LostFoundStatus.CLAIMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only OPEN or CLAIMED items can be marked returned (current status: " + item.getStatus().name() + ")");
        }

        LostFoundStatus previous = item.getStatus();
        item.setStatus(LostFoundStatus.RETURNED);
        item.setReturnedAt(Instant.now());

        itemRepository.save(item);
        recordHistory(item, previous, LostFoundStatus.RETURNED, currentUser,
                blankToNull(note) != null ? blankToNull(note) : "Item marked as returned");

        return toResponse(item, currentUser);
    }

    @Transactional
    public LostFoundResponse close(Long id, String note, String currentEmail) {
        User currentUser = requireUser(currentEmail);
        LostFoundItem item = requireItem(id);
        requireReporterOrAdmin(item, currentUser,
                "Only the reporter or an admin can close this item");

        if (item.getStatus() == LostFoundStatus.CLOSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Item is already CLOSED");
        }

        LostFoundStatus previous = item.getStatus();
        item.setStatus(LostFoundStatus.CLOSED);
        item.setClosedAt(Instant.now());

        itemRepository.save(item);
        recordHistory(item, previous, LostFoundStatus.CLOSED, currentUser,
                blankToNull(note) != null ? blankToNull(note) : "Report closed");

        return toResponse(item, currentUser);
    }

    @Transactional
    public LostFoundResponse reopen(Long id, String note, String currentEmail) {
        User currentUser = requireUser(currentEmail);
        LostFoundItem item = requireItem(id);
        requireReporterOrAdmin(item, currentUser,
                "Only the reporter or an admin can reopen this item");

        if (item.getStatus() != LostFoundStatus.RETURNED && item.getStatus() != LostFoundStatus.CLOSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only RETURNED or CLOSED items can be reopened (current status: " + item.getStatus().name() + ")");
        }

        LostFoundStatus previous = item.getStatus();
        item.setStatus(LostFoundStatus.OPEN);
        item.setClaimedBy(null);
        item.setClaimedAt(null);
        item.setClaimNote(null);
        item.setReturnedAt(null);
        item.setClosedAt(null);

        itemRepository.save(item);
        recordHistory(item, previous, LostFoundStatus.OPEN, currentUser,
                blankToNull(note) != null ? blankToNull(note) : "Report reopened");

        return toResponse(item, currentUser);
    }

    @Transactional
    public LostFoundResponse updateStatus(Long id, LostFoundStatusUpdateRequest req, String currentEmail) {
        LostFoundStatus target = req.status();
        LostFoundItem item = requireItem(id);

        return switch (target) {
            case CLAIMED -> claim(id, req.note(), currentEmail);
            case RETURNED -> markReturned(id, req.note(), currentEmail);
            case CLOSED -> close(id, req.note(), currentEmail);
            case OPEN -> {
                if (item.getStatus() == LostFoundStatus.CLAIMED) {
                    yield release(id, req.note(), currentEmail);
                }
                if (item.getStatus() == LostFoundStatus.RETURNED || item.getStatus() == LostFoundStatus.CLOSED) {
                    yield reopen(id, req.note(), currentEmail);
                }
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Item is already OPEN");
            }
        };
    }

    @Transactional
    public void delete(Long id, String currentEmail) {
        User currentUser = requireUser(currentEmail);
        LostFoundItem item = requireItem(id);
        requireReporterOrAdmin(item, currentUser,
                "Only the reporter or an admin can delete this item");
        itemRepository.delete(item);
    }

    private void recordHistory(LostFoundItem item,
                               LostFoundStatus fromStatus,
                               LostFoundStatus toStatus,
                               User actor,
                               String note) {
        LostFoundStatusHistory entry = LostFoundStatusHistory.builder()
                .item(item)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .changedBy(actor)
                .note(note)
                .build();
        historyRepository.save(entry);
    }

    private boolean matchesQuery(LostFoundItem item, String needle) {
        if (needle.isEmpty()) {
            return true;
        }
        return contains(item.getTitle(), needle)
                || contains(item.getDescription(), needle)
                || contains(item.getLocationText(), needle)
                || (item.getPlace() != null && contains(item.getPlace().getName(), needle))
                || contains(item.getReporter().getFullName(), needle)
                || contains(item.getReporter().getEmail(), needle);
    }

    private boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private User requireUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private LostFoundItem requireItem(Long id) {
        return itemRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lost/found item not found"));
    }

    private CampusPlace resolvePlace(Long placeId) {
        if (placeId == null) {
            return null;
        }
        return placeRepository.findById(placeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown campus place"));
    }

    private void requireReporterOrAdmin(LostFoundItem item, User user, String message) {
        if (!isReporter(item, user) && !isAdmin(user)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, message);
        }
    }

    private boolean isReporter(LostFoundItem item, User user) {
        return item.getReporter().getId().equals(user.getId());
    }

    private boolean isClaimer(LostFoundItem item, User user) {
        return item.getClaimedBy() != null && item.getClaimedBy().getId().equals(user.getId());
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

    private LostFoundResponse toResponse(LostFoundItem item, User currentUser) {
        boolean reporter = isReporter(item, currentUser);
        boolean claimer = isClaimer(item, currentUser);
        boolean admin = isAdmin(currentUser);
        LostFoundStatus status = item.getStatus();

        boolean canEdit = (reporter || admin) && (status == LostFoundStatus.OPEN || status == LostFoundStatus.CLAIMED);
        boolean canClaim = status == LostFoundStatus.OPEN && !reporter;
        boolean canRelease = status == LostFoundStatus.CLAIMED && (claimer || reporter || admin);
        boolean canReturn = (reporter || admin) && (status == LostFoundStatus.OPEN || status == LostFoundStatus.CLAIMED);
        boolean canClose = (reporter || admin) && status != LostFoundStatus.CLOSED;
        boolean canReopen = (reporter || admin) && (status == LostFoundStatus.RETURNED || status == LostFoundStatus.CLOSED);
        boolean canDelete = reporter || admin;

        return new LostFoundResponse(
                item.getId(),
                item.getItemType(),
                item.getTitle(),
                item.getDescription(),
                item.getPlace() != null ? item.getPlace().getId() : null,
                item.getPlace() != null ? item.getPlace().getName() : null,
                item.getLocationText(),
                item.getImageUrl(),
                item.getOccurredAt(),
                status,
                item.getReporter().getId(),
                item.getReporter().getFullName(),
                item.getReporter().getEmail(),
                item.getClaimedBy() != null ? item.getClaimedBy().getId() : null,
                item.getClaimedBy() != null ? item.getClaimedBy().getFullName() : null,
                item.getClaimedBy() != null ? item.getClaimedBy().getEmail() : null,
                item.getClaimedAt(),
                item.getClaimNote(),
                item.getReturnedAt(),
                item.getClosedAt(),
                item.getCreatedAt(),
                item.getUpdatedAt(),
                canEdit,
                canClaim,
                canRelease,
                canReturn,
                canClose,
                canReopen,
                canDelete
        );
    }

    private LostFoundHistoryResponse toHistoryResponse(LostFoundStatusHistory h) {
        return new LostFoundHistoryResponse(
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

