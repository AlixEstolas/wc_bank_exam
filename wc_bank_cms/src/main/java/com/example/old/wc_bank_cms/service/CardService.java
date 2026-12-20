package com.example.old.wc_bank_cms.service;

import com.example.old.wc_bank_cms.entity.Card;
import com.example.old.wc_bank_cms.repository.CardControlsRepository;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class CardService {

    @Resource
    CardControlsRepository cardControlsRepository;

    public Card createTestCard() {
        String id = UUID.randomUUID().toString();
        return cardControlsRepository.save(
                Card.builder()
                        .atmTransactionLimit(randomBigDecimal())
                        .onlineTransactionLimit(randomBigDecimal())
                        .overseasTransactionLimit(randomBigDecimal())
                        .cardId(id.substring(0, 8))
                        .cmsId(id)
                        .build()
        );

    }

    public static BigDecimal randomBigDecimal() {
        BigDecimal randomFactor = BigDecimal.valueOf(ThreadLocalRandom.current().nextDouble());
        BigDecimal range = BigDecimal.valueOf(100_000).subtract(BigDecimal.valueOf(1_000));

        return BigDecimal.valueOf(1_000).add(range.multiply(randomFactor))
                .setScale(2, RoundingMode.HALF_UP);
    }

    public Card getCard(String cmsId) {
        return cardControlsRepository.findById(cmsId).orElse(null);
    }
}
