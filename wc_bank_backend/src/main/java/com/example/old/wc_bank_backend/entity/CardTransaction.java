package com.example.old.wc_bank_backend.entity;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CardTransaction {
    private String transactionId;
    private String cmsId;
    private String merchant;
    private String category;
    private BigDecimal amount;
    private Instant transactionDate;
    private InstallmentPlan installment;
}
