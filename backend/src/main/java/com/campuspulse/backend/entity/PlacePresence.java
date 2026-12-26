package com.campuspulse.backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "place_presence")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlacePresence {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "place_id", nullable = false)
    private CampusPlace place;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;
}
