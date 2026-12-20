package com.example.old.wc_bank_cms.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;

@Document(collection = "card_changes")
public class CardChange {

    @Id
    private String cmsRef;
    private CardStatus status;
    private Boolean online;
    private Boolean overseas;
    private Boolean atm;
    private BigDecimal perTransactionLimit;
    private ChangeState state;
    private Instant acceptedAt;

    public CardChange() {
    }

    public String getCmsRef() {
        return cmsRef;
    }

    public void setCmsRef(String cmsRef) {
        this.cmsRef = cmsRef;
    }

    public CardStatus getStatus() {
        return status;
    }

    public void setStatus(CardStatus status) {
        this.status = status;
    }

    public Boolean getOnline() {
        return online;
    }

    public void setOnline(Boolean online) {
        this.online = online;
    }

    public Boolean getOverseas() {
        return overseas;
    }

    public void setOverseas(Boolean overseas) {
        this.overseas = overseas;
    }

    public Boolean getAtm() {
        return atm;
    }

    public void setAtm(Boolean atm) {
        this.atm = atm;
    }

    public BigDecimal getPerTransactionLimit() {
        return perTransactionLimit;
    }

    public void setPerTransactionLimit(BigDecimal perTransactionLimit) {
        this.perTransactionLimit = perTransactionLimit;
    }

    public ChangeState getState() {
        return state;
    }

    public void setState(ChangeState state) {
        this.state = state;
    }

    public Instant getAcceptedAt() {
        return acceptedAt;
    }

    public void setAcceptedAt(Instant acceptedAt) {
        this.acceptedAt = acceptedAt;
    }
}
