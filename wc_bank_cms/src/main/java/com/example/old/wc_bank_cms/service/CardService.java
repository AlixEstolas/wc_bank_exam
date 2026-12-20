package com.example.old.wc_bank_cms.service;

import com.example.old.wc_bank_cms.entity.Card;
import com.example.old.wc_bank_cms.entity.ProcessingCache;
import com.example.old.wc_bank_cms.repository.CardControlsRepository;
import com.example.old.wc_bank_cms.repository.ProcessingCacheRepository;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
@Slf4j
public class CardService {

    @Resource
    CardControlsRepository cardControlsRepository;
    @Resource
    ProcessingCacheRepository processingCacheRepository;


    private final ObjectMapper objectMapper = new ObjectMapper();


    public Card createTestCard() {
        String id = UUID.randomUUID().toString();
        return cardControlsRepository.save(
                Card.builder()
                        .perTransactionLimit(randomBigDecimal())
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

    public static long randomLong() {
        return ThreadLocalRandom.current().nextLong(10, 61); // 10..60 inclusive
    }

    public Card getCard(String cmsId) {
        Card existingCard = cardControlsRepository.findById(cmsId).orElse(null);
        if (Objects.isNull(existingCard)) return null;

        return existingCard;
    }

    public boolean isPending(Card existingCard) {
        boolean result = false;
        ProcessingCache existingCache =
                processingCacheRepository.findById(existingCard.getCmsId()).orElse(null);

        if (Objects.nonNull(existingCache)) {

            log.info("isPending cardID: {} expiresAt: {}", existingCache.getCardId(), existingCache.getExpiresAt());

            if (existingCache.getExpiresAt().isBefore(Instant.now())) {
                processingCacheRepository.delete(existingCache);
                result = false;
            } else
                result = true;
        }
        log.info("Pending check for cardID: {} returned {}", existingCard.getCardId(), result);
        return result;

    }

    public boolean lockCard(String cmsId) {
        Card currentCard = getCard(cmsId);
        if (Objects.isNull(currentCard) || isPending(currentCard)) return false;
        if (currentCard.isLock()) {
            log.info("Card is already locked.");
            return true;
        }
        ;

        currentCard.setLock(true);
        scheduleOperation(currentCard, "lock");
        return true;
    }


    public boolean unlockCard(String cmsId) {
        Card currentCard = getCard(cmsId);
        if (Objects.isNull(currentCard) || isPending(currentCard)) return false;
        if (!currentCard.isLock()) {
            log.info("Card is already unlocked.");
            return true;
        }

        currentCard.setLock(false);
        scheduleOperation(currentCard, "unlock");
        return true;
    }


    public boolean editCardControls(String cmsId, String changeList) {
        Card currentCard = getCard(cmsId);
        if (Objects.isNull(currentCard) || isPending(currentCard)) return false;

        JsonNode node = objectMapper.readTree(changeList);
        if (node.hasNonNull("online")) {
            currentCard.setOnline(node.get("online").asBoolean());
        }
        if (node.hasNonNull("overseas")) {
            currentCard.setOverseas(node.get("overseas").asBoolean());
        }
        if (node.hasNonNull("atm")) {
            currentCard.setAtm(node.get("atm").asBoolean());
        }
        if (node.hasNonNull("perTransactionLimit")) {
            currentCard.setPerTransactionLimit(node.get("perTransactionLimit").asDecimal());
        }

        scheduleOperation(currentCard, "controls");
        return true;
    }

    private void scheduleOperation(Card currentCard, String operation) {
        ProcessingCache cachedOperation = objectMapper.convertValue(currentCard, ProcessingCache.class);
        cachedOperation.setRequestedAt(Instant.now());
        cachedOperation.setExpiresAt(Instant.now().plusSeconds(65));
        cachedOperation.setOperation(operation);
        processingCacheRepository.save(cachedOperation);
        long delay = randomLong();
        log.info("{} operation delayed for {} seconds", operation, delay);

        Thread.ofVirtual().start(() -> {
            try {
                Thread.sleep(Duration.ofSeconds(delay));
                log.info("executing delayed {} save cardId: {}", operation, currentCard.getCardId());
                cardControlsRepository.save(currentCard);
                processingCacheRepository.delete(cachedOperation);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
        });
    }
}
