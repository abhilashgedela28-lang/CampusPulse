package com.campuspulse.backend.dto;

import com.campuspulse.backend.entity.CashRequestDirection;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CashRequestCreateRequest(
        @NotNull(message = "Direction is required (UPI_TO_CASH or CASH_TO_UPI)") CashRequestDirection direction,
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
        @Digits(integer = 8, fraction = 2, message = "Amount can have at most 2 decimal places")
        BigDecimal amount,
        @NotBlank(message = "Purpose is required") @Size(max = 240) String purpose,
        @Size(max = 160) String meetupLocation,
        @Size(max = 1000) String imageUrl,
        @Min(value = 1, message = "Expiry must be at least 1 hour")
        @Max(value = 72, message = "Expiry cannot exceed 72 hours")
        Integer expiresInHours
) {
}

