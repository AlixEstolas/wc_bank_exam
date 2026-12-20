package com.example.old.wc_bank_backend.entity;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Card {

    private String cmsRef;
    private String appCardId;
    private String customerId;
    private Status status;
    private Controls controls;
}
