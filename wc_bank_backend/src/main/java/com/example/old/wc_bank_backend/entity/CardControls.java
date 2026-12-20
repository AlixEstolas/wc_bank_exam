package com.example.old.wc_bank_backend.entity;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class CardControls {
    private Boolean online;
    private Boolean overseas;
    private Boolean atm;
    private BigDecimal perTransactionLimit;
}
