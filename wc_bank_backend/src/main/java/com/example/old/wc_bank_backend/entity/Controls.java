package com.example.old.wc_bank_backend.entity;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Controls {

    private Online online;
    private Overseas overseas;
    private Atm atm;
    private PerTransactionLimit perTransactionLimit;
}
