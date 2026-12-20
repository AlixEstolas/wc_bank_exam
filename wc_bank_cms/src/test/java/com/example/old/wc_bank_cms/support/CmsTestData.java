package com.example.old.wc_bank_cms.support;

import com.example.old.wc_bank_cms.entity.Card;
import com.example.old.wc_bank_cms.entity.CardStatus;
import com.example.old.wc_bank_cms.simulation.CmsCallSimulator;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.math.BigDecimal;
import java.time.Instant;

public class CmsTestData {

    public static final Instant FIXED_NOW = Instant.parse("2026-01-15T10:00:00Z");

    public static final String CMS_REF_1 = "CMS-0001";
    public static final String CMS_REF_2 = "CMS-0002";
    public static final String CMS_REF_3 = "CMS-0003";
    public static final String APP_CARD_ID_1 = "APP-0001";
    public static final String APP_CARD_ID_2 = "APP-0002";
    public static final String APP_CARD_ID_3 = "APP-0003";
    public static final String CUSTOMER_ID_1 = "CUST-1001";
    public static final String CUSTOMER_ID_2 = "CUST-2002";

    private final MongoTemplate mongoTemplate;

    public CmsTestData(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public void wipe() {
        mongoTemplate.dropCollection("cards");
        mongoTemplate.dropCollection("card_changes");
    }

    public void seed() {
        mongoTemplate.insert(card(CMS_REF_1, APP_CARD_ID_1, CUSTOMER_ID_1, CardStatus.UNLOCKED,
                true, false, true, "5000.00"));
        mongoTemplate.insert(card(CMS_REF_2, APP_CARD_ID_2, CUSTOMER_ID_1, CardStatus.UNLOCKED,
                false, true, false, "2500.50"));
        mongoTemplate.insert(card(CMS_REF_3, APP_CARD_ID_3, CUSTOMER_ID_2, CardStatus.LOCKED,
                true, true, true, "10000.00"));
    }

    public void reset(MutableClock clock, CmsCallSimulator simulator) {
        clock.set(FIXED_NOW);
        simulator.reset();
    }

    public static Card card(String cmsRef, String appCardId, String customerId, CardStatus status,
                            boolean online, boolean overseas, boolean atm, String perTransactionLimit) {
        Card card = new Card();
        card.setCmsRef(cmsRef);
        card.setAppCardId(appCardId);
        card.setCustomerId(customerId);
        card.setStatus(status);
        card.setOnline(online);
        card.setOverseas(overseas);
        card.setAtm(atm);
        card.setPerTransactionLimit(new BigDecimal(perTransactionLimit));
        return card;
    }
}
