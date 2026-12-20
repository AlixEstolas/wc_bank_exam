package com.example.wc_transactions_department_service.entity.fake_entities;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InstallmentPlan {
    private String loanId;
    private int termMonths;
    private BigDecimal monthlyInterestRatePercent;
    private BigDecimal monthlyPayment;
    private BigDecimal totalPayable;
    private Instant convertedAt;
}
