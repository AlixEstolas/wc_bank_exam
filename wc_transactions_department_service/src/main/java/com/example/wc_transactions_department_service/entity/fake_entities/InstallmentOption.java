package com.example.wc_transactions_department_service.entity.fake_entities;

import java.math.BigDecimal;

public record InstallmentOption(int termMonths, BigDecimal monthlyInterestRatePercent, BigDecimal monthlyPayment) {
}
