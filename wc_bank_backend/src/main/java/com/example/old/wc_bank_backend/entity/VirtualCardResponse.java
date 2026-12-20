package com.example.old.wc_bank_backend.entity;

import java.math.BigDecimal;

public record VirtualCardResponse(
        String cmsId,
        String cardId,
        String cardType,
        boolean lock,
        boolean online,
        boolean overseas,
        boolean atm,
        BigDecimal perTransactionLimit,
        String parentCard,
        String expiry,
        String cardholderName,
        String cvv
) {
}
