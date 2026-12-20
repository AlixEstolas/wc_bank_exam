package com.example.wc_transactions_department_service.service.fake_service;

import com.example.wc_transactions_department_service.client.CmsCardClient;
import com.example.wc_transactions_department_service.entity.fake_entities.CardTransaction;
import com.example.wc_transactions_department_service.entity.fake_entities.InstallmentOption;
import com.example.wc_transactions_department_service.entity.fake_entities.InstallmentOptionsResponse;
import com.example.wc_transactions_department_service.entity.fake_entities.InstallmentPlan;
import com.example.wc_transactions_department_service.entity.fake_entities.Loan;
import com.example.wc_transactions_department_service.repository.fake_repository.CardTransactionRepository;
import com.example.wc_transactions_department_service.repository.fake_repository.LoanRepository;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class InstallmentService {

    private record Term(int months, BigDecimal ratePercent) {
    }

    private static final List<Term> TERMS = List.of(
            new Term(3, new BigDecimal("1.50")),
            new Term(6, new BigDecimal("2.00")),
            new Term(9, new BigDecimal("2.50")),
            new Term(12, new BigDecimal("3.00"))
    );

    @Resource
    CmsCardClient cmsCardClient;
    @Resource
    CardTransactionRepository cardTransactionRepository;
    @Resource
    LoanRepository loanRepository;

    public record ConversionResult(int status, Loan loan, String message) {
    }

    public InstallmentOptionsResponse getOptions(String cmsId, String transactionId) {
        if (cmsCardClient.findCardType(cmsId).isEmpty()) return null; //check card if exists

        CardTransaction transaction = cardTransactionRepository.findById(transactionId).orElse(null);
        if (Objects.isNull(transaction) || !cmsId.equals(transaction.getCmsId())) return null;

        BigDecimal amount = transaction.getAmount();
        List<InstallmentOption> options = TERMS.stream()
                .map(term -> option(amount, term))
                .toList();

        return new InstallmentOptionsResponse(transaction.getTransactionId(), amount, options);
    }

    public ConversionResult convert(String cmsId, String transactionId, Integer termMonths) {
        Optional<String> cardType = cmsCardClient.findCardType(cmsId);
        if (cardType.isEmpty()) {
            return new ConversionResult(404, null, "Card not found");
        }
        CardTransaction transaction = cardTransactionRepository.findById(transactionId).orElse(null);
        if (Objects.isNull(transaction) || !cmsId.equals(transaction.getCmsId())) {
            return new ConversionResult(404, null, "Transaction not found");
        }
        Term term = Objects.isNull(termMonths) ? null : TERMS.stream()
                .filter(t -> t.months() == termMonths)
                .findFirst().orElse(null);
        if (Objects.isNull(term)) {
            return new ConversionResult(400, null, "Invalid installment term");
        }
        if (!"credit".equalsIgnoreCase(cardType.get())) {
            return new ConversionResult(409, null, "Installment conversion is only available for credit cards");
        }
        if (Objects.nonNull(transaction.getInstallment())) {
            return new ConversionResult(409, null, "Transaction is already on an installment plan");
        }

        BigDecimal amount = transaction.getAmount();
        BigDecimal totalPayable = totalPayable(amount, term);
        BigDecimal monthlyPayment = monthlyPayment(totalPayable, term.months());
        Instant convertedAt = Instant.now();
        Loan loan = Loan.builder()
                .loanId(UUID.randomUUID().toString())
                .cmsId(cmsId)
                .transactionId(transactionId)
                .merchant(transaction.getMerchant())
                .category(transaction.getCategory())
                .amount(amount)
                .termMonths(term.months())
                .monthlyInterestRatePercent(term.ratePercent())
                .monthlyPayment(monthlyPayment)
                .totalPayable(totalPayable)
                .convertedAt(convertedAt)
                .build();
        transaction.setInstallment(InstallmentPlan.builder()
                .loanId(loan.getLoanId())
                .termMonths(term.months())
                .monthlyInterestRatePercent(term.ratePercent())
                .monthlyPayment(monthlyPayment)
                .totalPayable(totalPayable)
                .convertedAt(convertedAt)
                .build());
        cardTransactionRepository.save(transaction);
        loanRepository.save(loan);
        return new ConversionResult(201, loan, null);
    }

    public List<Loan> getLoans(String cmsId) {
        if (cmsCardClient.findCardType(cmsId).isEmpty()) return null;
        return loanRepository.findByCmsIdOrderByConvertedAtDesc(cmsId);
    }

    private InstallmentOption option(BigDecimal amount, Term term) {
        BigDecimal total = totalPayable(amount, term);
        return new InstallmentOption(term.months(), term.ratePercent(), monthlyPayment(total, term.months()));
    }

    private BigDecimal totalPayable(BigDecimal amount, Term term) {
        BigDecimal monthlyRate = term.ratePercent().movePointLeft(2);
        return amount.multiply(
                        BigDecimal.ONE.add(monthlyRate.multiply(BigDecimal.valueOf(term.months()))))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal monthlyPayment(BigDecimal totalPayable, int termMonths) {
        return totalPayable.divide(BigDecimal.valueOf(termMonths), 2, RoundingMode.HALF_UP);
    }
}
