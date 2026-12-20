package com.example.old.wc_bank_cms.dto;

import com.example.old.wc_bank_cms.entity.Controls;
import com.example.old.wc_bank_cms.entity.Status;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CardResponse {

    private String cmsRef;
    private String appCardId;
    private String customerId;
    private Status status;
    private Controls controls;
}
