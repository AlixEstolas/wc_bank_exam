package com.example.old.wc_bank_cms.entity.fake_entities;

import java.math.BigDecimal;
import java.util.List;

public record InstallmentOptionsResponse(String transactionId, BigDecimal amount, List<InstallmentOption> options) {
}
