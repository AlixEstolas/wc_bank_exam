package com.example.old.wc_bank_cms.service;

import com.example.old.wc_bank_cms.entity.Card;
import com.example.old.wc_bank_cms.entity.CardControls;
import com.example.old.wc_bank_cms.entity.ProcessingCache;
import com.example.old.wc_bank_cms.repository.CardControlsRepository;
import com.example.old.wc_bank_cms.repository.ProcessingCacheRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CardServiceTest {

    private static final String CMS_ID = "cms-123";
    private static final String CARD_ID = "4111111111111111";

    private CardControlsRepository cardControlsRepository;
    private ProcessingCacheRepository processingCacheRepository;
    private CardService cardService;

    @BeforeEach
    void setUp() {
        cardControlsRepository = mock(CardControlsRepository.class);
        processingCacheRepository = mock(ProcessingCacheRepository.class);
        cardService = new CardService();
        cardService.cardControlsRepository = cardControlsRepository;
        cardService.processingCacheRepository = processingCacheRepository;
        setApplyDelay(0);
    }

    private void setApplyDelay(long seconds) {
        ReflectionTestUtils.setField(cardService, "minApplyDelaySeconds", seconds);
        ReflectionTestUtils.setField(cardService, "maxApplyDelaySeconds", seconds);
    }

    private static Card card() {
        return Card.builder()
                .cmsId(CMS_ID).cardId(CARD_ID).cardType("credit")
                .lock(false).online(true).overseas(true).atm(true)
                .perTransactionLimit(new BigDecimal("5000.00"))
                .build();
    }

    private static ProcessingCache pendingCache(Instant expiresAt) {
        ProcessingCache cache = new ProcessingCache();
        cache.setCmsId(CMS_ID);
        cache.setCardId(CARD_ID);
        cache.setExpiresAt(expiresAt);
        return cache;
    }

    private static CardControls controls(Boolean online, Boolean overseas, Boolean atm, String limit) {
        CardControls controls = new CardControls();
        controls.setOnline(online);
        controls.setOverseas(overseas);
        controls.setAtm(atm);
        controls.setPerTransactionLimit(limit == null ? null : new BigDecimal(limit));
        return controls;
    }

    @Test
    void editControlsRejectsLimitOutOfRange() {
        assertThatThrownBy(() -> cardService.editCardControls(CMS_ID, controls(null, null, null, "99.99")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("perTransactionLimit must be between 100 and 1000000");
        assertThatThrownBy(() -> cardService.editCardControls(CMS_ID, controls(null, null, null, "1000000.01")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("perTransactionLimit must be between 100 and 1000000");
        verifyNoInteractions(cardControlsRepository, processingCacheRepository);
    }

    @Test
    void editControlsRejectsMoreThanTwoDecimals() {
        assertThatThrownBy(() -> cardService.editCardControls(CMS_ID, controls(null, null, null, "100.505")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("perTransactionLimit can have at most 2 decimal places");
        verifyNoInteractions(cardControlsRepository, processingCacheRepository);
    }

    @Test
    void editControlsReturnsFalseWhenCardDoesNotExist() {
        when(cardControlsRepository.findById(CMS_ID)).thenReturn(Optional.empty());

        assertThat(cardService.editCardControls(CMS_ID, controls(false, null, null, null))).isFalse();
        verify(cardControlsRepository, never()).save(any(Card.class));
        verify(processingCacheRepository, never()).save(any(ProcessingCache.class));
    }

    @Test
    void editControlsReturnsFalseWhileAnOperationIsPending() {
        when(cardControlsRepository.findById(CMS_ID)).thenReturn(Optional.of(card()));
        when(processingCacheRepository.findById(CMS_ID))
                .thenReturn(Optional.of(pendingCache(Instant.now().plusSeconds(30))));

        assertThat(cardService.editCardControls(CMS_ID, controls(false, null, null, null))).isFalse();
        verify(cardControlsRepository, never()).save(any(Card.class));
        verify(processingCacheRepository, never()).save(any(ProcessingCache.class));
    }

    @Test
    void editControlsWithNoChangesReturnsTrueWithoutScheduling() {
        Card existing = card();
        when(cardControlsRepository.findById(CMS_ID)).thenReturn(Optional.of(existing));
        when(processingCacheRepository.findById(CMS_ID)).thenReturn(Optional.empty());

        assertThat(cardService.editCardControls(CMS_ID, controls(true, null, null, null))).isTrue();
        assertThat(cardService.editCardControls(CMS_ID, controls(null, null, null, "5000.00"))).isTrue();

        verify(processingCacheRepository, never()).save(any(ProcessingCache.class));
        verify(cardControlsRepository, never()).save(any(Card.class));
    }

    @Test
    void partialControlChangeMarksOnlyThatOperationPendingAndAppliesLater() {
        setApplyDelay(1);
        Card existing = card();
        when(cardControlsRepository.findById(CMS_ID)).thenReturn(Optional.of(existing));
        when(processingCacheRepository.findById(CMS_ID)).thenReturn(Optional.empty());

        assertThat(cardService.editCardControls(CMS_ID, controls(false, null, null, null))).isTrue();

        ArgumentCaptor<ProcessingCache> cacheCaptor = ArgumentCaptor.forClass(ProcessingCache.class);
        verify(processingCacheRepository).save(cacheCaptor.capture());
        ProcessingCache pending = cacheCaptor.getValue();
        assertThat(pending.isOnlineOperation()).isTrue();
        assertThat(pending.isOnline()).isFalse();
        assertThat(pending.isOverseasOperation()).isFalse();
        assertThat(pending.isAtmOperation()).isFalse();
        assertThat(pending.isLimitOperation()).isFalse();
        assertThat(pending.isLockOperation()).isFalse();
        assertThat(pending.getRequestedAt()).isNotNull();
        assertThat(pending.getExpiresAt()).isAfter(Instant.now());

        verify(cardControlsRepository, never()).save(any(Card.class));
        verify(cardControlsRepository, timeout(5000)).save(existing);
        assertThat(existing.isOnline()).isFalse();
        verify(processingCacheRepository, timeout(5000)).delete(pending);
    }

    @Test
    void pendingRecordIsPurgedOnceExpired() {
        ProcessingCache expired = pendingCache(Instant.now().minusSeconds(1));
        when(processingCacheRepository.findById(CMS_ID)).thenReturn(Optional.of(expired));

        assertThat(cardService.isPending(card())).isFalse();
        verify(processingCacheRepository).delete(expired);
    }

    @Test
    void isPendingWhileRecordNotExpired() {
        when(processingCacheRepository.findById(CMS_ID))
                .thenReturn(Optional.of(pendingCache(Instant.now().plusSeconds(30))));

        assertThat(cardService.isPending(card())).isTrue();
        verify(processingCacheRepository, never()).delete(any(ProcessingCache.class));
    }

    @Test
    void lockSchedulesDelayedApplyAndMarksLockPending() {
        Card existing = card();
        when(cardControlsRepository.findById(CMS_ID)).thenReturn(Optional.of(existing));
        when(processingCacheRepository.findById(CMS_ID)).thenReturn(Optional.empty());

        assertThat(cardService.lockCard(CMS_ID)).isTrue();

        ArgumentCaptor<ProcessingCache> cacheCaptor = ArgumentCaptor.forClass(ProcessingCache.class);
        verify(processingCacheRepository).save(cacheCaptor.capture());
        ProcessingCache pending = cacheCaptor.getValue();
        assertThat(pending.isLockOperation()).isTrue();
        assertThat(pending.isLock()).isTrue();

        verify(cardControlsRepository, timeout(5000)).save(existing);
        assertThat(existing.isLock()).isTrue();
        verify(processingCacheRepository, timeout(5000)).delete(pending);
    }

    @Test
    void lockOnAlreadyLockedCardReturnsTrueWithoutScheduling() {
        Card existing = card();
        existing.setLock(true);
        when(cardControlsRepository.findById(CMS_ID)).thenReturn(Optional.of(existing));
        when(processingCacheRepository.findById(CMS_ID)).thenReturn(Optional.empty());

        assertThat(cardService.lockCard(CMS_ID)).isTrue();
        verify(processingCacheRepository, never()).save(any(ProcessingCache.class));
        verify(cardControlsRepository, never()).save(any(Card.class));
    }

    @Test
    void lockReturnsFalseForUnknownCard() {
        when(cardControlsRepository.findById(CMS_ID)).thenReturn(Optional.empty());

        assertThat(cardService.lockCard(CMS_ID)).isFalse();
        verify(processingCacheRepository, never()).save(any(ProcessingCache.class));
    }

    @Test
    void lockReturnsFalseWhileOperationIsPending() {
        when(cardControlsRepository.findById(CMS_ID)).thenReturn(Optional.of(card()));
        when(processingCacheRepository.findById(CMS_ID))
                .thenReturn(Optional.of(pendingCache(Instant.now().plusSeconds(30))));

        assertThat(cardService.lockCard(CMS_ID)).isFalse();
        verify(processingCacheRepository, never()).save(any(ProcessingCache.class));
    }

    @Test
    void unlockSchedulesDelayedApplyAndMarksLockPending() {
        Card existing = card();
        existing.setLock(true);
        when(cardControlsRepository.findById(CMS_ID)).thenReturn(Optional.of(existing));
        when(processingCacheRepository.findById(CMS_ID)).thenReturn(Optional.empty());

        assertThat(cardService.unlockCard(CMS_ID)).isTrue();

        ArgumentCaptor<ProcessingCache> cacheCaptor = ArgumentCaptor.forClass(ProcessingCache.class);
        verify(processingCacheRepository).save(cacheCaptor.capture());
        assertThat(cacheCaptor.getValue().isLockOperation()).isTrue();
        assertThat(cacheCaptor.getValue().isLock()).isFalse();

        verify(cardControlsRepository, timeout(5000)).save(existing);
        assertThat(existing.isLock()).isFalse();
    }

    @Test
    void unlockOnAlreadyUnlockedCardReturnsTrueWithoutScheduling() {
        Card existing = card();
        when(cardControlsRepository.findById(CMS_ID)).thenReturn(Optional.of(existing));
        when(processingCacheRepository.findById(CMS_ID)).thenReturn(Optional.empty());

        assertThat(cardService.unlockCard(CMS_ID)).isTrue();
        verify(processingCacheRepository, never()).save(any(ProcessingCache.class));
        verify(cardControlsRepository, never()).save(any(Card.class));
    }

    @Test
    void getCardReturnsCardOrNull() {
        Card existing = card();
        when(cardControlsRepository.findById(CMS_ID)).thenReturn(Optional.of(existing));
        when(cardControlsRepository.findById("missing")).thenReturn(Optional.empty());

        assertThat(cardService.getCard(CMS_ID)).isSameAs(existing);
        assertThat(cardService.getCard("missing")).isNull();
    }

    @Test
    void getProcessingCachePurgesExpiredRecordAndReturnsNull() {
        ProcessingCache expired = pendingCache(Instant.now().minusSeconds(1));
        when(processingCacheRepository.findById(CMS_ID)).thenReturn(Optional.of(expired));

        assertThat(cardService.getProcessingCache(CMS_ID)).isNull();
        verify(processingCacheRepository).delete(expired);
    }

    @Test
    void getProcessingCacheReturnsFreshRecord() {
        ProcessingCache fresh = pendingCache(Instant.now().plusSeconds(30));
        when(processingCacheRepository.findById(CMS_ID)).thenReturn(Optional.of(fresh));

        assertThat(cardService.getProcessingCache(CMS_ID)).isSameAs(fresh);
        verify(processingCacheRepository, never()).delete(any(ProcessingCache.class));
    }

    @Test
    void recoverPendingOperationsReschedulesWithFreshDelayAndAppliesLater() {
        setApplyDelay(1);
        Card existing = card();
        ProcessingCache pending = pendingCache(Instant.now().plusSeconds(30));
        pending.setLock(true);
        pending.setLockOperation(true);
        pending.setOnline(false);
        pending.setOnlineOperation(true);
        pending.setAtm(false);
        pending.setAtmOperation(true);
        pending.setPerTransactionLimit(new BigDecimal("2500.00"));
        pending.setLimitOperation(true);
        when(processingCacheRepository.findAll()).thenReturn(List.of(pending));
        when(cardControlsRepository.findById(CMS_ID)).thenReturn(Optional.of(existing));

        cardService.recoverPendingOperations();

        ArgumentCaptor<ProcessingCache> cacheCaptor = ArgumentCaptor.forClass(ProcessingCache.class);
        verify(processingCacheRepository).delete(pending);
        verify(processingCacheRepository).save(cacheCaptor.capture());
        ProcessingCache rescheduled = cacheCaptor.getValue();
        assertThat(rescheduled.isLockOperation()).isTrue();
        assertThat(rescheduled.isOnlineOperation()).isTrue();
        assertThat(rescheduled.isOverseasOperation()).isFalse();
        assertThat(rescheduled.isAtmOperation()).isTrue();
        assertThat(rescheduled.isLimitOperation()).isTrue();
        assertThat(rescheduled.getRequestedAt()).isNotNull();
        assertThat(rescheduled.getExpiresAt()).isAfter(Instant.now());
        assertThat(existing.isLock()).isFalse();

        verify(cardControlsRepository, timeout(5000)).save(existing);
        assertThat(existing.isLock()).isTrue();
        assertThat(existing.isOnline()).isFalse();
        assertThat(existing.isOverseas()).isTrue();
        assertThat(existing.isAtm()).isFalse();
        assertThat(existing.getPerTransactionLimit()).isEqualByComparingTo("2500.00");
        verify(processingCacheRepository, timeout(5000).times(2)).delete(pending);
    }

    @Test
    void recoverPendingOperationsDropsRecordWhenCardIsMissing() {
        ProcessingCache pending = pendingCache(Instant.now().plusSeconds(30));
        pending.setLock(true);
        pending.setLockOperation(true);
        when(processingCacheRepository.findAll()).thenReturn(List.of(pending));
        when(cardControlsRepository.findById(CMS_ID)).thenReturn(Optional.empty());

        cardService.recoverPendingOperations();

        verify(processingCacheRepository).delete(pending);
        verify(processingCacheRepository, never()).save(any(ProcessingCache.class));
        verify(cardControlsRepository, never()).save(any(Card.class));
    }
}
