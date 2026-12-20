package com.example.old.wc_bank_cms.service;

public class ChangePendingException extends RuntimeException {

    public ChangePendingException(String cmsRef) {
        super("A change is already pending for card: " + cmsRef);
    }
}
