package com.example.old.wc_bank_cms.entity;


import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;

@Document
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Card {
    @Id
    private String cmsId;
    private String cardId;

    //PENDING or APPLIED
    private String changeStatus;

    //STATUS
    private boolean lock;


    //CONTROLS
    private boolean online;
    private boolean overseas;
    private boolean atm;
    private BigDecimal perTransactionLimit;
    private BigDecimal onlineTransactionLimit;
    private BigDecimal overseasTransactionLimit;
    private BigDecimal atmTransactionLimit;

}
