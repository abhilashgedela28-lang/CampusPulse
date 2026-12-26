package com.campuspulse.backend.dto;

import java.math.BigDecimal;

public record CashRequestSummaryResponse(
        long total,
        long open,
        long accepted,
        long completed,
        long cancelled,
        long upiToCash,
        long cashToUpi,
        BigDecimal maxAmount
) {
}

