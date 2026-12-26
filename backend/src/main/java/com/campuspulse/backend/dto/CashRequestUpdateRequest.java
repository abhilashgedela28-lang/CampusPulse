package com.campuspulse.backend.dto;

import com.campuspulse.backend.entity.CashRequestDirection;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CashRequestUpdateRequest(
        CashRequestDirection direction,
        @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
        @Digits(integer = 8, fraction = 2, message = "Amount can have at most 2 decimal places")
        BigDecimal amount,
        @Size(max = 240) String purpose,
        @Size(max = 160) String meetupLocation,
        @Size(max = 1000) String imageUrl
) {
}

