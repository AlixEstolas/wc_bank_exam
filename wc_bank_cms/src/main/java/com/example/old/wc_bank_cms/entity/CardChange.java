package com.example.old.wc_bank_cms.entity;

import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@Document(collection = "card_changes")
public class CardChange {

    @Id
    private String cmsRef;
    private String status;
    private Boolean online;
    private Boolean overseas;
    private Boolean atm;
    private BigDecimal perTransactionLimit;
    private String state;
    private Instant acceptedAt;
}
