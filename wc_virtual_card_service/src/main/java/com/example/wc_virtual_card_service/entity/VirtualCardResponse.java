package com.example.wc_virtual_card_service.entity;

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
