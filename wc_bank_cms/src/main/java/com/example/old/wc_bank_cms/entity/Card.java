package com.example.old.wc_bank_cms.entity;


import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;

@Document
@Getter
@Setter
@Builder
public class Card {
    @Id
    private String cmsId;
    private String cardId;
    private boolean lock;
    private boolean online;
    private boolean overseas;
    private boolean atm;
    private BigDecimal perTransactionLimit;
    private BigDecimal onlineTransactionLimit;
    private BigDecimal overseasTransactionLimit;
    private BigDecimal atmTransactionLimit;

}
