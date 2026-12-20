package com.example.old.wc_bank_cms.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;

@Document(collection = "cards")
public class Card {

    @Id
    private String cmsRef;
    private String appCardId;
    private String customerId;
    private CardStatus status;
    private boolean online;
    private boolean overseas;
    private boolean atm;
    private BigDecimal perTransactionLimit;

    public Card() {
    }

    public String getCmsRef() {
        return cmsRef;
    }

    public void setCmsRef(String cmsRef) {
        this.cmsRef = cmsRef;
    }

    public String getAppCardId() {
        return appCardId;
    }

    public void setAppCardId(String appCardId) {
        this.appCardId = appCardId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public CardStatus getStatus() {
        return status;
    }

    public void setStatus(CardStatus status) {
        this.status = status;
    }

    public boolean isOnline() {
        return online;
    }

    public void setOnline(boolean online) {
        this.online = online;
    }

    public boolean isOverseas() {
        return overseas;
    }

    public void setOverseas(boolean overseas) {
        this.overseas = overseas;
    }

    public boolean isAtm() {
        return atm;
    }

    public void setAtm(boolean atm) {
        this.atm = atm;
    }

    public BigDecimal getPerTransactionLimit() {
        return perTransactionLimit;
    }

    public void setPerTransactionLimit(BigDecimal perTransactionLimit) {
        this.perTransactionLimit = perTransactionLimit;
    }
}
