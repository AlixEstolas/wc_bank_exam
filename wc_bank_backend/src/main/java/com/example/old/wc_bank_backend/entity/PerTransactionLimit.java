package com.example.old.wc_bank_backend.entity;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class PerTransactionLimit {

    private BigDecimal value;
    private String state;
}
