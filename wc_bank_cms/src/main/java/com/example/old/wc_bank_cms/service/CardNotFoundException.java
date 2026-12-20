package com.example.old.wc_bank_cms.service;

public class CardNotFoundException extends RuntimeException {

    public CardNotFoundException(String cmsRef) {
        super("Card not found for CMS reference: " + cmsRef);
    }
}
