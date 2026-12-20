package com.example.old.wc_bank_cms.service;

import com.example.old.wc_bank_cms.config.CmsProperties;
import com.example.old.wc_bank_cms.dto.CardResponse;
import com.example.old.wc_bank_cms.dto.ControlsChangeRequest;
import com.example.old.wc_bank_cms.entity.Card;
import com.example.old.wc_bank_cms.entity.CardChange;
import com.example.old.wc_bank_cms.simulation.CmsCallSimulator;
import com.example.old.wc_bank_cms.support.CmsTestData;
import com.example.old.wc_bank_cms.support.MutableClock;
import com.example.old.wc_bank_cms.support.MutableClockConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static com.example.old.wc_bank_cms.support.CmsTestData.CMS_REF_1;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(MutableClockConfig.class)
class CardServiceTest {

    @Autowired
    private CardService cardService;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private MutableClock clock;

    @Autowired
    private CmsCallSimulator simulator;

    @Autowired
    private CmsProperties properties;

    private CmsTestData data;

    @BeforeEach
    void setUp() {
        data = new CmsTestData(mongoTemplate);
        data.wipe();
        data.seed();
        data.reset(clock, simulator);
    }

    @Test
    void pendingChangeIsStoredSeparatelyWithValuesAndAcceptedAt() {
        CardResponse response = cardService.submitStatusChange(CMS_REF_1, "LOCKED");

        assertThat(response.getStatus().getValue()).isEqualTo("LOCKED");
        assertThat(response.getStatus().getState()).isEqualTo("PENDING");
        assertThat(response.getControls().getOnline().isValue()).isTrue();
        assertThat(response.getControls().getOnline().getState()).isEqualTo("NONE");

        Card storedCard = mongoTemplate.findById(CMS_REF_1, Card.class);
        assertThat(storedCard.getStatus()).isEqualTo("UNLOCKED");

        List<CardChange> changes = mongoTemplate.findAll(CardChange.class);
        assertThat(changes).hasSize(1);
        CardChange change = changes.get(0);
        assertThat(change.getCmsRef()).isEqualTo(CMS_REF_1);
        assertThat(change.getStatus()).isEqualTo("LOCKED");
        assertThat(change.getOnline()).isNull();
        assertThat(change.getOverseas()).isNull();
        assertThat(change.getAtm()).isNull();
        assertThat(change.getPerTransactionLimit()).isNull();
        assertThat(change.getState()).isEqualTo("PENDING");
        assertThat(change.getAcceptedAt()).isEqualTo(CmsTestData.FIXED_NOW);
        assertThat(properties.changeEffectDelay()).isNotNull();
    }

    @Test
    void conflictRejectsAnyChangeKindWhilePending() {
        cardService.submitStatusChange(CMS_REF_1, "LOCKED");
        CardChange changeBefore = mongoTemplate.findById(CMS_REF_1, CardChange.class);
        Card cardBefore = mongoTemplate.findById(CMS_REF_1, Card.class);

        assertThatThrownBy(() -> cardService.submitStatusChange(CMS_REF_1, "LOCKED"))
                .isInstanceOf(ChangePendingException.class);
        assertThatThrownBy(() -> cardService.submitStatusChange(CMS_REF_1, "UNLOCKED"))
                .isInstanceOf(ChangePendingException.class);
        assertThatThrownBy(() -> cardService.submitControlsChange(CMS_REF_1,
                controlsChange(false, true, false, "750.25")))
                .isInstanceOf(ChangePendingException.class);

        assertThat(mongoTemplate.findAll(CardChange.class)).hasSize(1);
        assertThat(mongoTemplate.findById(CMS_REF_1, CardChange.class))
                .usingRecursiveComparison()
                .isEqualTo(changeBefore);
        assertThat(mongoTemplate.findById(CMS_REF_1, Card.class))
                .usingRecursiveComparison()
                .isEqualTo(cardBefore);
    }

    @Test
    void effectBoundaryIsExactlyAcceptedAtPlusDelay() {
        cardService.submitStatusChange(CMS_REF_1, "LOCKED");
        Instant acceptedAt = CmsTestData.FIXED_NOW;
        Duration delay = properties.changeEffectDelay();

        clock.set(acceptedAt.plus(delay).minusNanos(1));
        CardResponse beforeBoundary = cardService.getCard(CMS_REF_1);
        assertThat(beforeBoundary.getStatus().getValue()).isEqualTo("LOCKED");
        assertThat(beforeBoundary.getStatus().getState()).isEqualTo("PENDING");
        assertThat(mongoTemplate.findById(CMS_REF_1, Card.class).getStatus()).isEqualTo("UNLOCKED");

        clock.set(acceptedAt.plus(delay));
        CardResponse atBoundary = cardService.getCard(CMS_REF_1);
        assertThat(atBoundary.getStatus().getValue()).isEqualTo("LOCKED");
        assertThat(atBoundary.getStatus().getState()).isEqualTo("APPLIED");
        assertThat(mongoTemplate.findById(CMS_REF_1, Card.class).getStatus()).isEqualTo("LOCKED");
    }

    @Test
    void appliedRecordPersistsUntilReplacedByNewChange() {
        cardService.submitStatusChange(CMS_REF_1, "LOCKED");
        clock.advance(properties.changeEffectDelay());

        CardResponse firstRead = cardService.getCard(CMS_REF_1);
        CardResponse secondRead = cardService.getCard(CMS_REF_1);
        assertThat(firstRead.getStatus().getValue()).isEqualTo("LOCKED");
        assertThat(firstRead.getStatus().getState()).isEqualTo("APPLIED");
        assertThat(secondRead.getStatus().getValue()).isEqualTo("LOCKED");
        assertThat(secondRead.getStatus().getState()).isEqualTo("APPLIED");
        CardChange applied = mongoTemplate.findById(CMS_REF_1, CardChange.class);
        assertThat(applied.getState()).isEqualTo("APPLIED");

        clock.advance(Duration.ofSeconds(1));
        Instant newAcceptedAt = CmsTestData.FIXED_NOW.plus(properties.changeEffectDelay()).plusSeconds(1);
        CardResponse replaced = cardService.submitControlsChange(CMS_REF_1,
                controlsChange(false, true, false, "750.25"));

        assertThat(replaced.getStatus().getValue()).isEqualTo("LOCKED");
        assertThat(replaced.getStatus().getState()).isEqualTo("NONE");
        assertThat(replaced.getControls().getOnline().isValue()).isFalse();
        assertThat(replaced.getControls().getOnline().getState()).isEqualTo("PENDING");

        List<CardChange> changes = mongoTemplate.findAll(CardChange.class);
        assertThat(changes).hasSize(1);
        CardChange newRecord = changes.get(0);
        assertThat(newRecord.getCmsRef()).isEqualTo(CMS_REF_1);
        assertThat(newRecord.getStatus()).isNull();
        assertThat(newRecord.getOnline()).isFalse();
        assertThat(newRecord.getOverseas()).isTrue();
        assertThat(newRecord.getAtm()).isFalse();
        assertThat(newRecord.getPerTransactionLimit()).isEqualByComparingTo("750.25");
        assertThat(newRecord.getState()).isEqualTo("PENDING");
        assertThat(newRecord.getAcceptedAt()).isEqualTo(newAcceptedAt);
    }

    private static ControlsChangeRequest controlsChange(boolean online, boolean overseas, boolean atm, String limit) {
        ControlsChangeRequest request = new ControlsChangeRequest();
        request.setOnline(online);
        request.setOverseas(overseas);
        request.setAtm(atm);
        request.setPerTransactionLimit(new BigDecimal(limit));
        return request;
    }
}
