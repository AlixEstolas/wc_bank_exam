package com.example.old.wc_bank_backend.entity;

import java.math.BigDecimal;

public record InstallmentOption(int termMonths, BigDecimal monthlyInterestRatePercent, BigDecimal monthlyPayment) {
}
