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
        String cardType = ThreadLocalRandom.current().nextBoolean() ? "credit" : "debit";
        return cardControlsRepository.save(
                Card.builder()
                        .perTransactionLimit(randomBigDecimal())
                        .cardId(uniqueCardNumber(cardType))
                        .cmsId(id)
                        .cardType(cardType)
                        .build()
        );

    }

    private String uniqueCardNumber(String cardType) {
        String cardNumber = CardNumberGenerator.generate(cardType);
        while (cardControlsRepository.existsByCardId(cardNumber)) {
            cardNumber = CardNumberGenerator.generate(cardType);
        }
        return cardNumber;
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

    public ProcessingCache getProcessingCache(String cmsId) {
        ProcessingCache existingCache =
                processingCacheRepository.findById(cmsId).orElse(null);
        if (Objects.isNull(existingCache)) return null;
        return existingCache;
    }

    public boolean isPending(Card existingCard) {
        boolean result = false;
        ProcessingCache existingCache = getProcessingCache(existingCard.getCmsId());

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

        ProcessingCache cachedOperation = objectMapper.convertValue(currentCard, ProcessingCache.class);

        JsonNode node = objectMapper.readTree(changeList);
        if (node.hasNonNull("online")) {
            log.info("mapping online");
            if(currentCard.isOnline() != node.get("online").asBoolean()){
                currentCard.setOnline(node.get("online").asBoolean());
                cachedOperation.setOnline(node.get("online").asBoolean());
                cachedOperation.setOnlineOperation(true);
            }
        }
        if (node.hasNonNull("overseas")) {
            log.info("mapping overseas");
            if(currentCard.isOverseas() != node.get("overseas").asBoolean()){
                currentCard.setOverseas(node.get("overseas").asBoolean());
                cachedOperation.setOverseas(node.get("overseas").asBoolean());
                cachedOperation.setOverseasOperation(true);
            }
        }
        if (node.hasNonNull("atm")) {
            log.info("mapping atm");
            if(currentCard.isAtm() != node.get("atm").asBoolean()){
                currentCard.setAtm(node.get("atm").asBoolean());
                cachedOperation.setAtm(node.get("atm").asBoolean());
                cachedOperation.setAtmOperation(true);
            }
        }
        if (node.hasNonNull("perTransactionLimit")) {
            log.info("mapping perTransactionLimit");
            if (!(currentCard.getPerTransactionLimit().compareTo(node.get("perTransactionLimit").asDecimal())==0)) {
                currentCard.setPerTransactionLimit(node.get("perTransactionLimit").asDecimal());
                cachedOperation.setPerTransactionLimit(node.get("perTransactionLimit").asDecimal());
                cachedOperation.setLimitOperation(true);
            }
        }

        cachedOperation.setRequestedAt(Instant.now());
        cachedOperation.setExpiresAt(Instant.now().plusSeconds(65));
        processingCacheRepository.save(cachedOperation);
        long delay = randomLong();
        log.info("editControls operation delayed for {} seconds", delay);

        Thread.ofVirtual().start(() -> {
            try {
                Thread.sleep(Duration.ofSeconds(delay));
                log.info("executing delayed editControls save cardId: {}", currentCard.getCardId());
                cardControlsRepository.save(currentCard);
                processingCacheRepository.delete(cachedOperation);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
        });
        return true;
    }

    private void scheduleOperation(Card currentCard, String operation) {
        ProcessingCache cachedOperation = objectMapper.convertValue(currentCard, ProcessingCache.class);
        cachedOperation.setRequestedAt(Instant.now());
        cachedOperation.setExpiresAt(Instant.now().plusSeconds(65));
        cachedOperation.setLockOperation(true);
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
