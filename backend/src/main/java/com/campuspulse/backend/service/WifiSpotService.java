package com.campuspulse.backend.service;

import com.campuspulse.backend.dto.*;
import com.campuspulse.backend.entity.*;
import com.campuspulse.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class WifiSpotService {

    private final CampusPlaceRepository placeRepository;
    private final UserRepository userRepository;
    private final WifiPostRepository postRepository;
    private final MediaObjectRepository mediaRepository;
    private final PostPhotoRepository photoRepository;
    private final PlacePresenceRepository presenceRepository;

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    public List<WifiSpotResponse> list(String email, String q, boolean includeInactive) {
        User current = requireUser(email);
        List<CampusPlace> spots = includeInactive && isAdmin(current)
                ? placeRepository.findAll().stream()
                        .filter(p -> p.getCategory() == PlaceCategory.WIFI_SPOT)
                        .sorted(Comparator.comparing(CampusPlace::getName, String.CASE_INSENSITIVE_ORDER))
                        .toList()
                : placeRepository.findByCategoryAndActiveTrueOrderByNameAsc(PlaceCategory.WIFI_SPOT);

        String query = blankToNull(q);
        return spots.stream()
                .filter(p -> query == null || contains(p.getName(), query) || contains(p.getBuilding(), query)
                        || contains(p.getWifiSsid(), query) || contains(p.getDescription(), query))
                .map(p -> toSpotResponse(p, current))
                .toList();
    }

    public WifiSpotResponse getById(Long id, String email) {
        return toSpotResponse(requireSpot(id), requireUser(email));
    }

    public WifiSpotSummaryResponse summary() {
        List<CampusPlace> spots = placeRepository.findByCategoryAndActiveTrueOrderByNameAsc(PlaceCategory.WIFI_SPOT);
        List<WifiPost> reviews = postRepository.findByKindAndDeletedFalseOrderByCreatedAtDesc(PostKind.WIFI_SPOT);
        long peoplePresent = spots.stream()
                .mapToLong(p -> presenceRepository.countByPlaceIdAndLastSeenAtAfter(p.getId(), Instant.now().minusSeconds(900)))
                .sum();
        List<Integer> ratings = reviews.stream().map(WifiPost::getWifiRating)
                .filter(Objects::nonNull).map(Short::intValue).toList();
        double average = ratings.isEmpty() ? 0 : ratings.stream().mapToInt(Integer::intValue).average().orElse(0);
        long activeCount = spots.size();
        return new WifiSpotSummaryResponse(spots.size(), activeCount, reviews.size(), peoplePresent, average);
    }

    @Transactional
    public WifiSpotResponse createSpot(WifiSpotCreateRequest request, String email) {
        User admin = requireAdmin(email);
        CampusPlace spot = CampusPlace.builder()
                .name(request.name().trim())
                .category(PlaceCategory.WIFI_SPOT)
                .building(blankToNull(request.building()))
                .floor(blankToNull(request.floor()))
                .description(blankToNull(request.description()))
                .wifiSsid(blankToNull(request.wifiSsid()))
                .latitude(request.latitude())
                .longitude(request.longitude())
                .radiusM(30)
                .active(request.active() == null || request.active())
                .build();
        return toSpotResponse(placeRepository.save(spot), admin);
    }

    @Transactional
    public WifiSpotResponse updateSpot(Long id, WifiSpotCreateRequest request, String email) {
        User admin = requireAdmin(email);
        CampusPlace spot = requireSpot(id);
        if (request.name() != null) {
            if (request.name().trim().isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name cannot be blank");
            spot.setName(request.name().trim());
        }
        if (request.building() != null) spot.setBuilding(blankToNull(request.building()));
        if (request.floor() != null) spot.setFloor(blankToNull(request.floor()));
        if (request.description() != null) spot.setDescription(blankToNull(request.description()));
        if (request.wifiSsid() != null) spot.setWifiSsid(blankToNull(request.wifiSsid()));
        if (request.latitude() != null) spot.setLatitude(request.latitude());
        if (request.longitude() != null) spot.setLongitude(request.longitude());
        if (request.active() != null) spot.setActive(request.active());
        return toSpotResponse(placeRepository.save(spot), admin);
    }

    @Transactional
    public void deleteSpot(Long id, String email) {
        requireAdmin(email);
        placeRepository.delete(requireSpot(id));
    }

    public List<WifiReviewResponse> reviews(Long spotId, String email) {
        User current = requireUser(email);
        CampusPlace spot = requireSpot(spotId);
        return postRepository.findByKindAndDeletedFalseAndPlaceIdOrderByCreatedAtDesc(PostKind.WIFI_SPOT, spot.getId()).stream()
                .map(post -> toReview(post, current))
                .toList();
    }

    @Transactional
    public WifiReviewResponse createReview(Long spotId, String body, Integer rating,
                                           List<MultipartFile> images, String email) {
        User author = requireUser(email);
        CampusPlace spot = requireSpot(spotId);
        if (rating == null || rating < 1 || rating > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Wi-Fi rating must be between 1 and 5");
        }
        String text = blankToNull(body);
        if (text == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Review text is required");

        WifiPost post = WifiPost.builder()
                .author(author).place(spot).kind(PostKind.WIFI_SPOT)
                .body(text).wifiRating(rating.shortValue()).build();
        post = postRepository.save(post);

        if (images != null) {
            if (images.size() > 5) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Maximum 5 images allowed");
            short index = 0;
            for (MultipartFile image : images) {
                if (image == null || image.isEmpty()) continue;
                MediaObject media = storeImage(author, image);
                PostPhoto photo = PostPhoto.builder()
                        .post(post).media(media).sortOrder(index++).build();
                photoRepository.save(photo);
            }
        }
        return toReview(post, author);
    }

    @Transactional
    public void deleteReview(Long reviewId, String email) {
        User current = requireUser(email);
        WifiPost post = postRepository.findById(reviewId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Wi-Fi review not found"));
        if (!post.getAuthor().getId().equals(current.getId()) && !isAdmin(current)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the author or admin can delete this review");
        }
        post.setDeleted(true);
        postRepository.save(post);
    }

    @Transactional
    public void checkIn(Long spotId, String email) {
        User user = requireUser(email);
        CampusPlace spot = requireSpot(spotId);
        presenceRepository.save(PlacePresence.builder()
                .userId(user.getId()).place(spot).lastSeenAt(Instant.now()).build());
    }

    @Transactional
    public void checkOut(Long spotId, String email) {
        User user = requireUser(email);
        requireSpot(spotId);
        presenceRepository.deleteByUserIdAndPlaceId(user.getId(), spotId);
    }

    private MediaObject storeImage(User owner, MultipartFile file) {
        String contentType = file.getContentType();
        if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only image files are allowed");
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each image must be at most 5 MB");
        }
        try {
            Path directory = Paths.get(uploadDir).toAbsolutePath().normalize();
            Files.createDirectories(directory);
            String original = file.getOriginalFilename();
            String extension = original != null && original.contains(".")
                    ? original.substring(original.lastIndexOf('.')) : ".jpg";
            String storageName = UUID.randomUUID() + extension;
            Path target = directory.resolve(storageName);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return mediaRepository.save(MediaObject.builder()
                    .owner(owner)
                    .storageKey("/uploads/" + storageName)
                    .originalName(original)
                    .contentType(contentType)
                    .sizeBytes(file.getSize())
                    .build());
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not store uploaded image");
        }
    }

    private WifiSpotResponse toSpotResponse(CampusPlace spot, User current) {
        List<WifiPost> reviews = postRepository.findByKindAndDeletedFalseAndPlaceIdOrderByCreatedAtDesc(PostKind.WIFI_SPOT, spot.getId());
        List<Integer> ratings = reviews.stream().map(WifiPost::getWifiRating)
                .filter(Objects::nonNull).map(Short::intValue).toList();
        double average = ratings.isEmpty() ? 0 : ratings.stream().mapToInt(Integer::intValue).average().orElse(0);
        long present = presenceRepository.countByPlaceIdAndLastSeenAtAfter(spot.getId(), Instant.now().minusSeconds(900));
        boolean admin = isAdmin(current);
        return new WifiSpotResponse(
                spot.getId(), spot.getName(), spot.getBuilding(), spot.getFloor(), formatLocation(spot),
                spot.getDescription(), spot.getWifiSsid(), spot.getLatitude(), spot.getLongitude(),
                spot.isActive(), average, reviews.size(), present, spot.getCreatedAt(), admin);
    }

    private WifiReviewResponse toReview(WifiPost post, User current) {
        List<String> urls = photoRepository.findByPostOrderBySortOrderAsc(post).stream()
                .map(photo -> photo.getMedia().getStorageKey()).toList();
        boolean canDelete = isAdmin(current) || post.getAuthor().getId().equals(current.getId());
        return new WifiReviewResponse(post.getId(), post.getPlace().getId(), post.getPlace().getName(),
                post.getBody(), post.getWifiRating() != null ? post.getWifiRating().intValue() : null,
                post.getAuthor().getId(), post.getAuthor().getFullName(),
                post.getCreatedAt(), urls, canDelete);
    }

    private CampusPlace requireSpot(Long id) {
        CampusPlace spot = placeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Wi-Fi spot not found"));
        if (spot.getCategory() != PlaceCategory.WIFI_SPOT) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Wi-Fi spot not found");
        }
        return spot;
    }

    private User requireAdmin(String email) {
        User user = requireUser(email);
        if (!isAdmin(user)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins can manage Wi-Fi spots");
        return user;
    }

    private User requireUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private boolean isAdmin(User user) { return user.getRole() == Role.ADMIN; }

    private String formatLocation(CampusPlace p) {
        if (p.getBuilding() != null && p.getFloor() != null) return p.getBuilding() + " - " + p.getFloor();
        if (p.getBuilding() != null) return p.getBuilding();
        return p.getFloor();
    }

    private String blankToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private boolean contains(String value, String needle) {
        return value != null && needle != null
                && value.toLowerCase(Locale.ROOT).contains(needle.toLowerCase(Locale.ROOT));
    }
}
