package com.campuspulse.backend.service;

import com.campuspulse.backend.dto.CanteenCreateRequest;
import com.campuspulse.backend.dto.CanteenResponse;
import com.campuspulse.backend.dto.CanteenSummaryResponse;
import com.campuspulse.backend.dto.CanteenUpdateRequest;
import com.campuspulse.backend.entity.CampusPlace;
import com.campuspulse.backend.entity.PlaceCategory;
import com.campuspulse.backend.entity.Role;
import com.campuspulse.backend.entity.User;
import com.campuspulse.backend.repository.CampusPlaceRepository;
import com.campuspulse.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class CanteenService {

    private final CampusPlaceRepository placeRepository;
    private final UserRepository userRepository;

    public List<CanteenResponse> list(String email, String q, boolean includeInactive) {
        User currentUser = requireUser(email);
        boolean admin = isAdmin(currentUser);
        List<CampusPlace> places = admin && includeInactive
                ? placeRepository.findAll().stream()
                        .filter(place -> place.getCategory() == PlaceCategory.CANTEEN)
                        .sorted((a, b) -> a.getName().compareToIgnoreCase(b.getName()))
                        .toList()
                : placeRepository.findByCategoryAndActiveTrueOrderByNameAsc(PlaceCategory.CANTEEN);

        String query = blankToNull(q);
        return places.stream()
                .filter(place -> query == null || contains(place.getName(), query)
                        || contains(place.getBuilding(), query)
                        || contains(place.getFloor(), query)
                        || contains(place.getDescription(), query))
                .map(place -> toResponse(place, currentUser))
                .toList();
    }

    public CanteenResponse getById(Long id, String email) {
        User currentUser = requireUser(email);
        return toResponse(requireCanteen(id), currentUser);
    }

    public CanteenSummaryResponse summary() {
        List<CampusPlace> active = placeRepository.findByCategoryAndActiveTrueOrderByNameAsc(PlaceCategory.CANTEEN);
        long totalCapacity = active.stream()
                .map(CampusPlace::getCapacity)
                .filter(value -> value != null)
                .mapToLong(Integer::longValue)
                .sum();
        return new CanteenSummaryResponse(active.size(), totalCapacity, active.size());
    }

    @Transactional
    public CanteenResponse create(CanteenCreateRequest request, String email) {
        User currentUser = requireAdmin(email);
        CampusPlace canteen = CampusPlace.builder()
                .name(request.name().trim())
                .category(PlaceCategory.CANTEEN)
                .building(blankToNull(request.building()))
                .floor(blankToNull(request.floor()))
                .description(blankToNull(request.description()))
                .latitude(request.latitude())
                .longitude(request.longitude())
                .capacity(request.capacity())
                .radiusM(request.radiusM() != null ? request.radiusM() : 30)
                .active(request.active() == null || request.active())
                .build();
        return toResponse(placeRepository.save(canteen), currentUser);
    }

    @Transactional
    public CanteenResponse update(Long id, CanteenUpdateRequest request, String email) {
        User currentUser = requireAdmin(email);
        CampusPlace canteen = requireCanteen(id);

        if (request.name() != null) {
            if (request.name().trim().isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Canteen name cannot be blank");
            }
            canteen.setName(request.name().trim());
        }
        if (request.building() != null) {
            canteen.setBuilding(blankToNull(request.building()));
        }
        if (request.floor() != null) {
            canteen.setFloor(blankToNull(request.floor()));
        }
        if (request.description() != null) {
            canteen.setDescription(blankToNull(request.description()));
        }
        if (request.latitude() != null) {
            canteen.setLatitude(request.latitude());
        }
        if (request.longitude() != null) {
            canteen.setLongitude(request.longitude());
        }
        if (request.capacity() != null) {
            canteen.setCapacity(request.capacity());
        }
        if (request.radiusM() != null) {
            canteen.setRadiusM(request.radiusM());
        }
        if (request.active() != null) {
            canteen.setActive(request.active());
        }
        return toResponse(placeRepository.save(canteen), currentUser);
    }

    @Transactional
    public void delete(Long id, String email) {
        requireAdmin(email);
        CampusPlace canteen = requireCanteen(id);
        placeRepository.delete(canteen);
    }

    private CampusPlace requireCanteen(Long id) {
        CampusPlace place = placeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Canteen not found"));
        if (place.getCategory() != PlaceCategory.CANTEEN) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Canteen not found");
        }
        return place;
    }

    private User requireAdmin(String email) {
        User user = requireUser(email);
        if (!isAdmin(user)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins can manage canteens");
        }
        return user;
    }

    private User requireUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private boolean isAdmin(User user) {
        return user.getRole() == Role.ADMIN;
    }

    private CanteenResponse toResponse(CampusPlace place, User currentUser) {
        boolean admin = isAdmin(currentUser);
        String location = formatLocation(place);
        return new CanteenResponse(
                place.getId(),
                place.getName(),
                place.getBuilding(),
                place.getFloor(),
                location,
                place.getDescription(),
                place.getLatitude(),
                place.getLongitude(),
                place.getCapacity(),
                place.getRadiusM(),
                place.isActive(),
                place.getCreatedAt(),
                admin,
                admin);
    }

    private String formatLocation(CampusPlace place) {
        if (place.getBuilding() != null && place.getFloor() != null) {
            return place.getBuilding() + " - " + place.getFloor();
        }
        if (place.getBuilding() != null) {
            return place.getBuilding();
        }
        return place.getFloor();
    }

    private String blankToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle.toLowerCase(Locale.ROOT));
    }
}
