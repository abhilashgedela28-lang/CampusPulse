package com.campuspulse.backend.dto;

import jakarta.validation.constraints.Size;

public record LostFoundStatusActionRequest(
        @Size(max = 300) String note
) {
}

