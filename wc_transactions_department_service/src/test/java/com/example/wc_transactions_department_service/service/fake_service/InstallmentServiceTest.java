package com.example.wc_transactions_department_service.service.fake_service;

import com.example.wc_transactions_department_service.client.CmsCardClient;
import com.example.wc_transactions_department_service.entity.fake_entities.CardTransaction;
import com.example.wc_transactions_department_service.entity.fake_entities.InstallmentOption;
import com.example.wc_transactions_department_service.entity.fake_entities.InstallmentOptionsResponse;
import com.example.wc_transactions_department_service.entity.fake_entities.InstallmentPlan;
import com.example.wc_transactions_department_service.entity.fake_entities.Loan;
import com.example.wc_transactions_department_service.repository.fake_repository.CardTransactionRepository;
import com.example.wc_transactions_department_service.repository.fake_repository.LoanRepository;
import com.example.wc_transactions_department_service.service.fake_service.InstallmentService.ConversionResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class InstallmentServiceTest {

    private static final String CMS_ID = "cms-123";
    private static final String TX_ID = "tx-1";

    private CmsCardClient cmsCardClient;
    private CardTransactionRepository cardTransactionRepository;
    private LoanRepository loanRepository;
    private InstallmentService installmentService;

    @BeforeEach
    void setUp() {
        cmsCardClient = mock(CmsCardClient.class);
        cardTransactionRepository = mock(CardTransactionRepository.class);
        loanRepository = mock(LoanRepository.class);
        installmentService = new InstallmentService();
        installmentService.cmsCardClient = cmsCardClient;
        installmentService.cardTransactionRepository = cardTransactionRepository;
        installmentService.loanRepository = loanRepository;
    }

    private static CardTransaction transaction(String amount) {
        return CardTransaction.builder()
                .transactionId(TX_ID).cmsId(CMS_ID)
                .merchant("Shopee PH").category("Shopping")
                .amount(new BigDecimal(amount))
                .build();
    }

    @Test
    void optionsUseAllFourTermsWithCorrectTotalsAndMonthlyPayments() {
        when(cmsCardClient.findCardType(CMS_ID)).thenReturn(Optional.of("credit"));
        when(cardTransactionRepository.findById(TX_ID)).thenReturn(Optional.of(transaction("10000.00")));

        InstallmentOptionsResponse response = installmentService.getOptions(CMS_ID, TX_ID);

        assertThat(response.transactionId()).isEqualTo(TX_ID);
        assertThat(response.amount()).isEqualByComparingTo("10000.00");
        assertThat(response.options()).hasSize(4);
        assertThat(response.options()).extracting(InstallmentOption::termMonths).containsExactly(3, 6, 9, 12);
        assertThat(response.options()).extracting(InstallmentOption::monthlyInterestRatePercent)
                .containsExactly(new BigDecimal("1.50"), new BigDecimal("2.00"),
                        new BigDecimal("2.50"), new BigDecimal("3.00"));
        assertThat(response.options().get(0).monthlyPayment()).isEqualByComparingTo("3483.33");
        assertThat(response.options().get(1).monthlyPayment()).isEqualByComparingTo("1866.67");
        assertThat(response.options().get(2).monthlyPayment()).isEqualByComparingTo("1361.11");
        assertThat(response.options().get(3).monthlyPayment()).isEqualByComparingTo("1133.33");
    }

    @Test
    void optionsRoundTotalAndMonthlyPaymentHalfUp() {
        when(cmsCardClient.findCardType(CMS_ID)).thenReturn(Optional.of("credit"));
        when(cardTransactionRepository.findById(TX_ID)).thenReturn(Optional.of(transaction("999.99")));

        InstallmentOptionsResponse response = installmentService.getOptions(CMS_ID, TX_ID);

        // 6 months: 999.99 * (1 + 0.02*6) = 1119.9888 -> 1119.99; 1119.99 / 6 = 186.665 -> 186.67
        assertThat(response.options().get(1).monthlyPayment()).isEqualByComparingTo("186.67");
    }

    @Test
    void optionsReturnNullWhenCardOrTransactionIsUnknown() {
        when(cmsCardClient.findCardType("missing")).thenReturn(Optional.empty());
        when(cmsCardClient.findCardType(CMS_ID)).thenReturn(Optional.of("credit"));
        when(cardTransactionRepository.findById("missing-tx")).thenReturn(Optional.empty());
        when(cardTransactionRepository.findById("foreign-tx")).thenReturn(Optional.of(
                CardTransaction.builder().transactionId("foreign-tx").cmsId("other-cms")
                        .amount(new BigDecimal("100.00")).build()));

        assertThat(installmentService.getOptions("missing", TX_ID)).isNull();
        assertThat(installmentService.getOptions(CMS_ID, "missing-tx")).isNull();
        assertThat(installmentService.getOptions(CMS_ID, "foreign-tx")).isNull();
    }

    @Test
    void convertReturns404WhenCardIsUnknown() {
        when(cmsCardClient.findCardType("missing")).thenReturn(Optional.empty());

        ConversionResult result = installmentService.convert("missing", TX_ID, 3);

        assertThat(result.status()).isEqualTo(404);
        verifyNoInteractions(cardTransactionRepository, loanRepository);
    }

    @Test
    void convertReturns404WhenTransactionIsUnknownOrBelongsToAnotherCard() {
        when(cmsCardClient.findCardType(CMS_ID)).thenReturn(Optional.of("credit"));
        when(cardTransactionRepository.findById("missing-tx")).thenReturn(Optional.empty());
        when(cardTransactionRepository.findById("foreign-tx")).thenReturn(Optional.of(
                CardTransaction.builder().transactionId("foreign-tx").cmsId("other-cms")
                        .amount(new BigDecimal("100.00")).build()));

        assertThat(installmentService.convert(CMS_ID, "missing-tx", 3).status()).isEqualTo(404);
        assertThat(installmentService.convert(CMS_ID, "foreign-tx", 3).status()).isEqualTo(404);
        verify(loanRepository, never()).save(any(Loan.class));
    }

    @Test
    void convertRejectsUnsupportedTerms() {
        when(cmsCardClient.findCardType(CMS_ID)).thenReturn(Optional.of("credit"));
        when(cardTransactionRepository.findById(TX_ID)).thenReturn(Optional.of(transaction("1000.00")));

        assertThat(installmentService.convert(CMS_ID, TX_ID, null).status()).isEqualTo(400);
        assertThat(installmentService.convert(CMS_ID, TX_ID, 2).status()).isEqualTo(400);
        assertThat(installmentService.convert(CMS_ID, TX_ID, 24).status()).isEqualTo(400);
        verify(loanRepository, never()).save(any(Loan.class));
        verify(cardTransactionRepository, never()).save(any(CardTransaction.class));
    }

    @Test
    void convertReturns409ForDebitCards() {
        when(cmsCardClient.findCardType(CMS_ID)).thenReturn(Optional.of("debit"));
        when(cardTransactionRepository.findById(TX_ID)).thenReturn(Optional.of(transaction("1000.00")));

        ConversionResult result = installmentService.convert(CMS_ID, TX_ID, 3);

        assertThat(result.status()).isEqualTo(409);
        assertThat(result.message()).isEqualTo("Installment conversion is only available for credit cards");
        verify(loanRepository, never()).save(any(Loan.class));
    }

    @Test
    void convertReturns409WhenTransactionIsAlreadyConverted() {
        CardTransaction alreadyConverted = transaction("1000.00");
        alreadyConverted.setInstallment(InstallmentPlan.builder().loanId("loan-1").termMonths(3).build());
        when(cmsCardClient.findCardType(CMS_ID)).thenReturn(Optional.of("credit"));
        when(cardTransactionRepository.findById(TX_ID)).thenReturn(Optional.of(alreadyConverted));

        ConversionResult result = installmentService.convert(CMS_ID, TX_ID, 3);

        assertThat(result.status()).isEqualTo(409);
        assertThat(result.message()).isEqualTo("Transaction is already on an installment plan");
        verify(loanRepository, never()).save(any(Loan.class));
        verify(cardTransactionRepository, never()).save(any(CardTransaction.class));
    }

    @Test
    void convertCreatesLoanWithComputedTotalsAndMarksTransaction() {
        CardTransaction tx = transaction("10000.00");
        when(cmsCardClient.findCardType(CMS_ID)).thenReturn(Optional.of("credit"));
        when(cardTransactionRepository.findById(TX_ID)).thenReturn(Optional.of(tx));

        ConversionResult result = installmentService.convert(CMS_ID, TX_ID, 3);

        assertThat(result.status()).isEqualTo(201);
        assertThat(result.message()).isNull();
        Loan loan = result.loan();
        assertThat(loan).isNotNull();
        assertThat(loan.getLoanId()).isNotBlank();
        assertThat(loan.getCmsId()).isEqualTo(CMS_ID);
        assertThat(loan.getTransactionId()).isEqualTo(TX_ID);
        assertThat(loan.getMerchant()).isEqualTo("Shopee PH");
        assertThat(loan.getCategory()).isEqualTo("Shopping");
        assertThat(loan.getAmount()).isEqualByComparingTo("10000.00");
        assertThat(loan.getTermMonths()).isEqualTo(3);
        assertThat(loan.getMonthlyInterestRatePercent()).isEqualByComparingTo("1.50");
        assertThat(loan.getMonthlyPayment()).isEqualByComparingTo("3483.33");
        assertThat(loan.getTotalPayable()).isEqualByComparingTo("10450.00");
        assertThat(loan.getConvertedAt()).isNotNull();

        assertThat(tx.getInstallment()).isNotNull();
        assertThat(tx.getInstallment().getLoanId()).isEqualTo(loan.getLoanId());
        assertThat(tx.getInstallment().getTermMonths()).isEqualTo(3);
        assertThat(tx.getInstallment().getMonthlyPayment()).isEqualByComparingTo("3483.33");
        assertThat(tx.getInstallment().getTotalPayable()).isEqualByComparingTo("10450.00");

        verify(cardTransactionRepository).save(tx);
        verify(loanRepository).save(loan);
    }

    @Test
    void loansReturnNullForUnknownCardAndListForKnownCard() {
        Loan loan = Loan.builder().loanId("loan-1").cmsId(CMS_ID).build();
        when(cmsCardClient.findCardType("missing")).thenReturn(Optional.empty());
        when(cmsCardClient.findCardType(CMS_ID)).thenReturn(Optional.of("credit"));
        when(loanRepository.findByCmsIdOrderByConvertedAtDesc(CMS_ID)).thenReturn(List.of(loan));

        assertThat(installmentService.getLoans("missing")).isNull();
        assertThat(installmentService.getLoans(CMS_ID)).containsExactly(loan);
    }
}
