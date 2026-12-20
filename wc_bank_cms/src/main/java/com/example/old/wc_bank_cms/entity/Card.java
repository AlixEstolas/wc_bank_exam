package com.example.old.wc_bank_cms.entity;

import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;

@Getter
@Setter
@Document(collection = "cards")
public class Card {

    @Id
    private String cmsRef;
    private String appCardId;
    private String customerId;
    private String status;
    private boolean online;
    private boolean overseas;
    private boolean atm;
    private BigDecimal perTransactionLimit;
}
