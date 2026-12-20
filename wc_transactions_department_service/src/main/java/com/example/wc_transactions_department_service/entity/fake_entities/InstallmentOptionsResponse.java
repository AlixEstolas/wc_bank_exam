package com.example.wc_transactions_department_service.entity.fake_entities;

import java.math.BigDecimal;
import java.util.List;

public record InstallmentOptionsResponse(String transactionId, BigDecimal amount, List<InstallmentOption> options) {
}
