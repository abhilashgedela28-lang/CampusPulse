package com.campuspulse.backend.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CanteenCreateRequest(
        @NotBlank(message = "Canteen name is required") @Size(max = 120) String name,
        @Size(max = 80) String building,
        @Size(max = 20) String floor,
        @Size(max = 2000) String description,
        @DecimalMin(value = "-90.0", message = "Latitude must be between -90 and 90")
        @DecimalMax(value = "90.0", message = "Latitude must be between -90 and 90")
        BigDecimal latitude,
        @DecimalMin(value = "-180.0", message = "Longitude must be between -180 and 180")
        @DecimalMax(value = "180.0", message = "Longitude must be between -180 and 180")
        BigDecimal longitude,
        @Min(value = 1, message = "Capacity must be at least 1") Integer capacity,
        @Min(value = 1, message = "Radius must be at least 1") Integer radiusM,
        Boolean active
) {
}
