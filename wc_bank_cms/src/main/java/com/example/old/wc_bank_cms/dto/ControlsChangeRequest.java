package com.example.old.wc_bank_cms.dto;

import java.math.BigDecimal;

public record ControlsChangeRequest(
        Boolean online,
        Boolean overseas,
        Boolean atm,
        BigDecimal perTransactionLimit) {
}
