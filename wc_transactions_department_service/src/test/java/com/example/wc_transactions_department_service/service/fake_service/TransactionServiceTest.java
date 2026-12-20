package com.example.wc_transactions_department_service.service.fake_service;

import com.example.wc_transactions_department_service.client.CmsCardClient;
import com.example.wc_transactions_department_service.entity.fake_entities.CardTransaction;
import com.example.wc_transactions_department_service.repository.fake_repository.CardTransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TransactionServiceTest {

    private static final String CMS_ID = "cms-123";

    private CmsCardClient cmsCardClient;
    private CardTransactionRepository cardTransactionRepository;
    private TransactionService transactionService;

    @BeforeEach
    void setUp() {
        cmsCardClient = mock(CmsCardClient.class);
        cardTransactionRepository = mock(CardTransactionRepository.class);
        transactionService = new TransactionService();
        transactionService.cmsCardClient = cmsCardClient;
        transactionService.cardTransactionRepository = cardTransactionRepository;
    }

    @Test
    void returnsNullWhenCardIsUnknown() {
        when(cmsCardClient.findCardType("missing")).thenReturn(Optional.empty());

        assertThat(transactionService.getTransactions("missing")).isNull();
        verifyNoInteractions(cardTransactionRepository);
    }

    @Test
    void returnsExistingTransactionsWithoutRegenerating() {
        CardTransaction existing = CardTransaction.builder()
                .transactionId("tx-1").cmsId(CMS_ID)
                .merchant("Grab").category("Transport")
                .amount(new BigDecimal("100.00"))
                .transactionDate(Instant.now())
                .build();
        when(cmsCardClient.findCardType(CMS_ID)).thenReturn(Optional.of("credit"));
        when(cardTransactionRepository.findByCmsIdOrderByTransactionDateDesc(CMS_ID))
                .thenReturn(List.of(existing));

        List<CardTransaction> result = transactionService.getTransactions(CMS_ID);

        assertThat(result).containsExactly(existing);
        verify(cardTransactionRepository, never()).saveAll(any());
    }

    @Test
    void generatesAndStoresPastPurchasesWhenNoneExist() {
        when(cmsCardClient.findCardType(CMS_ID)).thenReturn(Optional.of("credit"));
        when(cardTransactionRepository.findByCmsIdOrderByTransactionDateDesc(CMS_ID))
                .thenReturn(List.of());

        List<CardTransaction> result = transactionService.getTransactions(CMS_ID);

        assertThat(result).isNotEmpty();
        assertThat(result).allSatisfy(tx -> {
            assertThat(tx.getTransactionId()).isNotBlank();
            assertThat(tx.getCmsId()).isEqualTo(CMS_ID);
            assertThat(tx.getMerchant()).isNotBlank();
            assertThat(tx.getAmount()).isPositive();
            assertThat(tx.getTransactionDate()).isBeforeOrEqualTo(Instant.now());
        });
        assertThat(result).isSortedAccordingTo(
                Comparator.comparing(CardTransaction::getTransactionDate).reversed());
        verify(cardTransactionRepository).saveAll(result);
    }
}
