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
public class CardTransaction {
    @Id
    private String transactionId;
    private String cmsId;
    private String merchant;
    private String category;
    private BigDecimal amount;
    private Instant transactionDate;
    private InstallmentPlan installment;
}
