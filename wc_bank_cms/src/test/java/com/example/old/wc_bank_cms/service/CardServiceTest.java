package com.example.old.wc_bank_cms.service;

import com.example.old.wc_bank_cms.config.CmsProperties;
import com.example.old.wc_bank_cms.dto.CardResponse;
import com.example.old.wc_bank_cms.dto.ControlsChangeRequest;
import com.example.old.wc_bank_cms.dto.FieldState;
import com.example.old.wc_bank_cms.entity.Card;
import com.example.old.wc_bank_cms.entity.CardChange;
import com.example.old.wc_bank_cms.entity.CardStatus;
import com.example.old.wc_bank_cms.entity.ChangeState;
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
        CardResponse response = cardService.submitStatusChange(CMS_REF_1, CardStatus.LOCKED);

        assertThat(response.status().value()).isEqualTo(CardStatus.LOCKED);
        assertThat(response.status().state()).isEqualTo(FieldState.PENDING);
        assertThat(response.controls().online().value()).isTrue();
        assertThat(response.controls().online().state()).isEqualTo(FieldState.NONE);

        Card storedCard = mongoTemplate.findById(CMS_REF_1, Card.class);
        assertThat(storedCard.getStatus()).isEqualTo(CardStatus.UNLOCKED);

        List<CardChange> changes = mongoTemplate.findAll(CardChange.class);
        assertThat(changes).hasSize(1);
        CardChange change = changes.get(0);
        assertThat(change.getCmsRef()).isEqualTo(CMS_REF_1);
        assertThat(change.getStatus()).isEqualTo(CardStatus.LOCKED);
        assertThat(change.getOnline()).isNull();
        assertThat(change.getOverseas()).isNull();
        assertThat(change.getAtm()).isNull();
        assertThat(change.getPerTransactionLimit()).isNull();
        assertThat(change.getState()).isEqualTo(ChangeState.PENDING);
        assertThat(change.getAcceptedAt()).isEqualTo(CmsTestData.FIXED_NOW);
        assertThat(properties.changeEffectDelay()).isNotNull();
    }

    @Test
    void conflictRejectsAnyChangeKindWhilePending() {
        cardService.submitStatusChange(CMS_REF_1, CardStatus.LOCKED);
        CardChange changeBefore = mongoTemplate.findById(CMS_REF_1, CardChange.class);
        Card cardBefore = mongoTemplate.findById(CMS_REF_1, Card.class);

        assertThatThrownBy(() -> cardService.submitStatusChange(CMS_REF_1, CardStatus.LOCKED))
                .isInstanceOf(ChangePendingException.class);
        assertThatThrownBy(() -> cardService.submitStatusChange(CMS_REF_1, CardStatus.UNLOCKED))
                .isInstanceOf(ChangePendingException.class);
        assertThatThrownBy(() -> cardService.submitControlsChange(CMS_REF_1,
                new ControlsChangeRequest(false, true, false, new BigDecimal("750.25"))))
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
        cardService.submitStatusChange(CMS_REF_1, CardStatus.LOCKED);
        Instant acceptedAt = CmsTestData.FIXED_NOW;
        Duration delay = properties.changeEffectDelay();

        clock.set(acceptedAt.plus(delay).minusNanos(1));
        CardResponse beforeBoundary = cardService.getCard(CMS_REF_1);
        assertThat(beforeBoundary.status().value()).isEqualTo(CardStatus.LOCKED);
        assertThat(beforeBoundary.status().state()).isEqualTo(FieldState.PENDING);
        assertThat(mongoTemplate.findById(CMS_REF_1, Card.class).getStatus()).isEqualTo(CardStatus.UNLOCKED);

        clock.set(acceptedAt.plus(delay));
        CardResponse atBoundary = cardService.getCard(CMS_REF_1);
        assertThat(atBoundary.status().value()).isEqualTo(CardStatus.LOCKED);
        assertThat(atBoundary.status().state()).isEqualTo(FieldState.APPLIED);
        assertThat(mongoTemplate.findById(CMS_REF_1, Card.class).getStatus()).isEqualTo(CardStatus.LOCKED);
    }

    @Test
    void appliedRecordPersistsUntilReplacedByNewChange() {
        cardService.submitStatusChange(CMS_REF_1, CardStatus.LOCKED);
        clock.advance(properties.changeEffectDelay());

        CardResponse firstRead = cardService.getCard(CMS_REF_1);
        CardResponse secondRead = cardService.getCard(CMS_REF_1);
        assertThat(firstRead.status().value()).isEqualTo(CardStatus.LOCKED);
        assertThat(firstRead.status().state()).isEqualTo(FieldState.APPLIED);
        assertThat(secondRead.status().value()).isEqualTo(CardStatus.LOCKED);
        assertThat(secondRead.status().state()).isEqualTo(FieldState.APPLIED);
        CardChange applied = mongoTemplate.findById(CMS_REF_1, CardChange.class);
        assertThat(applied.getState()).isEqualTo(ChangeState.APPLIED);

        clock.advance(Duration.ofSeconds(1));
        Instant newAcceptedAt = CmsTestData.FIXED_NOW.plus(properties.changeEffectDelay()).plusSeconds(1);
        CardResponse replaced = cardService.submitControlsChange(CMS_REF_1,
                new ControlsChangeRequest(false, true, false, new BigDecimal("750.25")));

        assertThat(replaced.status().value()).isEqualTo(CardStatus.LOCKED);
        assertThat(replaced.status().state()).isEqualTo(FieldState.NONE);
        assertThat(replaced.controls().online().value()).isFalse();
        assertThat(replaced.controls().online().state()).isEqualTo(FieldState.PENDING);

        List<CardChange> changes = mongoTemplate.findAll(CardChange.class);
        assertThat(changes).hasSize(1);
        CardChange newRecord = changes.get(0);
        assertThat(newRecord.getCmsRef()).isEqualTo(CMS_REF_1);
        assertThat(newRecord.getStatus()).isNull();
        assertThat(newRecord.getOnline()).isFalse();
        assertThat(newRecord.getOverseas()).isTrue();
        assertThat(newRecord.getAtm()).isFalse();
        assertThat(newRecord.getPerTransactionLimit()).isEqualByComparingTo("750.25");
        assertThat(newRecord.getState()).isEqualTo(ChangeState.PENDING);
        assertThat(newRecord.getAcceptedAt()).isEqualTo(newAcceptedAt);
    }
}
