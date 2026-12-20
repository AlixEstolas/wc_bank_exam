package com.example.old.wc_bank_cms.entity.fake_entities;

import java.math.BigDecimal;

public record InstallmentOption(int termMonths, BigDecimal monthlyInterestRatePercent, BigDecimal monthlyPayment) {
}
