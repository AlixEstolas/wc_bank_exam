package com.example.old.wc_bank_cms.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class ControlsChangeRequest {

    private Boolean online;
    private Boolean overseas;
    private Boolean atm;
    private BigDecimal perTransactionLimit;
}
