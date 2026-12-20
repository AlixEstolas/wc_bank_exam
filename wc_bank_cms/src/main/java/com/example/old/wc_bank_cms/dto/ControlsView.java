package com.example.old.wc_bank_cms.dto;

import java.math.BigDecimal;

public record ControlsView(
        FieldView<Boolean> online,
        FieldView<Boolean> overseas,
        FieldView<Boolean> atm,
        FieldView<BigDecimal> perTransactionLimit) {
}
