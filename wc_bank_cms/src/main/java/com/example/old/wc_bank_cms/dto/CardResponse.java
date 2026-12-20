package com.example.old.wc_bank_cms.dto;

import com.example.old.wc_bank_cms.entity.CardStatus;

public record CardResponse(
        String cmsRef,
        String appCardId,
        String customerId,
        FieldView<CardStatus> status,
        ControlsView controls) {
}
