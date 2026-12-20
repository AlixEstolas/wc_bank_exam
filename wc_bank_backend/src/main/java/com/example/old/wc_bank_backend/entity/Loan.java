package com.example.old.wc_bank_backend.entity;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Loan {
    private String loanId;
    private String cmsId;
    private String transactionId;
    private String merchant;
    private String category;
    private BigDecimal amount;
    private int termMonths;
    private BigDecimal monthlyInterestRatePercent;
    private BigDecimal monthlyPayment;
    private BigDecimal totalPayable;
    private Instant convertedAt;
}
