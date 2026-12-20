package com.example.wc_virtual_card_service.entity;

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

    //TYPE
    private String cardType;

    //STATUS
    private boolean lock;

    //CONTROLS
    private boolean online;
    private boolean overseas;
    private boolean atm;
    private BigDecimal perTransactionLimit;

    //VIRTUAL CARD
    private String parentCard;
    private String expiry;
    private String cardholderName;
}
