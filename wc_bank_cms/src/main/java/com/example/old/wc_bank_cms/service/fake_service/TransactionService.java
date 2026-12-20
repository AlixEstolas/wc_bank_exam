package com.example.old.wc_bank_cms.service.fake_service;

import com.example.old.wc_bank_cms.entity.fake_entities.CardTransaction;
import com.example.old.wc_bank_cms.repository.CardControlsRepository;
import com.example.old.wc_bank_cms.repository.fake_repository.CardTransactionRepository;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class TransactionService {

    private record MerchantTemplate(String merchant, String category) {
    }

    private static final List<MerchantTemplate> MERCHANTS = List.of(
            new MerchantTemplate("Shopee PH", "Shopping"),
            new MerchantTemplate("Lazada", "Shopping"),
            new MerchantTemplate("Grab", "Transport"),
            new MerchantTemplate("Jollibee", "Food"),
            new MerchantTemplate("Starbucks", "Food"),
            new MerchantTemplate("SM Supermarket", "Groceries"),
            new MerchantTemplate("Puregold", "Groceries"),
            new MerchantTemplate("Meralco", "Bills"),
            new MerchantTemplate("Globe Telecom", "Bills"),
            new MerchantTemplate("Netflix", "Entertainment"),
            new MerchantTemplate("Mercury Drug", "Health"),
            new MerchantTemplate("Petron", "Transport")
    );

    @Resource
    CardControlsRepository cardControlsRepository;
    @Resource
    CardTransactionRepository cardTransactionRepository;

    public List<CardTransaction> getTransactions(String cmsId) {
        if (!cardControlsRepository.existsById(cmsId)) return null;

        List<CardTransaction> existing =
                cardTransactionRepository.findByCmsIdOrderByTransactionDateDesc(cmsId);
        if (!existing.isEmpty()) return existing;

        List<CardTransaction> generated = generateRandomTransactions(cmsId);
        cardTransactionRepository.saveAll(generated);
        return generated;
    }

    private List<CardTransaction> generateRandomTransactions(String cmsId) {
        int count = ThreadLocalRandom.current().nextInt(5, 16);
        Instant now = Instant.now();
        List<CardTransaction> transactions = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            MerchantTemplate template =
                    MERCHANTS.get(ThreadLocalRandom.current().nextInt(MERCHANTS.size()));
            transactions.add(CardTransaction.builder()
                    .transactionId(UUID.randomUUID().toString())
                    .cmsId(cmsId)
                    .merchant(template.merchant())
                    .category(template.category())
                    .amount(randomAmount())
                    .transactionDate(now.minus(Duration.ofMinutes(
                            ThreadLocalRandom.current().nextLong(60, 90 * 24 * 60))))
                    .build());
        }
        transactions.sort(Comparator.comparing(CardTransaction::getTransactionDate).reversed());
        return transactions;
    }

    private static BigDecimal randomAmount() {
        long cents = ThreadLocalRandom.current().nextLong(5_000, 5_000_001);
        return BigDecimal.valueOf(cents, 2);
    }
}
