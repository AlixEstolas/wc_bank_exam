package com.example.wc_transactions_department_service.entity.fake_entities;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;

@Document
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Loan {
    @Id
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
