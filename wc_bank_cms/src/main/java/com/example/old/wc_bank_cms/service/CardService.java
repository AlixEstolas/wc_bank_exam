package com.example.old.wc_bank_cms.service;

import com.example.old.wc_bank_cms.entity.Card;
import com.example.old.wc_bank_cms.entity.CardControls;
import com.example.old.wc_bank_cms.entity.ProcessingCache;
import com.example.old.wc_bank_cms.repository.CardControlsRepository;
import com.example.old.wc_bank_cms.repository.ProcessingCacheRepository;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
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

    @Value("${cms.apply-delay.min-seconds:10}")
    private long minApplyDelaySeconds = 10;
    @Value("${cms.apply-delay.max-seconds:60}")
    private long maxApplyDelaySeconds = 60;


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

    private long nextApplyDelaySeconds() {
        return ThreadLocalRandom.current().nextLong(minApplyDelaySeconds, maxApplyDelaySeconds + 1);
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
        if (existingCache.getExpiresAt().isBefore(Instant.now())) {
            log.info("Pending record expired for cardID: {} expiresAt: {}", existingCache.getCardId(), existingCache.getExpiresAt());
            processingCacheRepository.delete(existingCache);
            return null;
        }
        return existingCache;
    }

    public boolean isPending(Card existingCard) {
        boolean result = Objects.nonNull(getProcessingCache(existingCard.getCmsId()));
        log.info("Pending check for cardID: {} returned {}", existingCard.getCardId(), result);
        return result;
    }

    public void recoverPendingOperations() {
        for (ProcessingCache pending : processingCacheRepository.findAll()) {
            processingCacheRepository.delete(pending);
            Card card = cardControlsRepository.findById(pending.getCmsId()).orElse(null);
            if (Objects.isNull(card)) {
                log.info("Recovering pending operation for missing cardID: {}, dropping record", pending.getCardId());
                continue;
            }
            pending.setRequestedAt(Instant.now());
            pending.setExpiresAt(Instant.now().plusSeconds(65));
            processingCacheRepository.save(pending);
            long delay = nextApplyDelaySeconds();
            log.info("Recovered pending operation delayed for {} seconds cardId: {}", delay, card.getCardId());
            Thread.ofVirtual().start(() -> {
                try {
                    Thread.sleep(Duration.ofSeconds(delay));
                    if (pending.isLockOperation()) card.setLock(pending.isLock());
                    if (pending.isOnlineOperation()) card.setOnline(pending.isOnline());
                    if (pending.isOverseasOperation()) card.setOverseas(pending.isOverseas());
                    if (pending.isAtmOperation()) card.setAtm(pending.isAtm());
                    if (pending.isLimitOperation()) card.setPerTransactionLimit(pending.getPerTransactionLimit());
                    log.info("executing recovered pending save cardId: {}", card.getCardId());
                    cardControlsRepository.save(card);
                    processingCacheRepository.delete(pending);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            });
        }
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


    public boolean editCardControls(String cmsId, CardControls changeList) {
        BigDecimal limit = changeList.getPerTransactionLimit();
        if (limit != null && (limit.compareTo(new BigDecimal("100")) < 0 || limit.compareTo(new BigDecimal("1000000")) > 0)) {
            throw new IllegalArgumentException("perTransactionLimit must be between 100 and 1000000");
        }
        if (limit != null && limit.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("perTransactionLimit can have at most 2 decimal places");
        }
        Card currentCard = getCard(cmsId);
        if (Objects.isNull(currentCard) || isPending(currentCard)) return false;

        ProcessingCache cachedOperation = objectMapper.convertValue(currentCard, ProcessingCache.class);
        boolean changed = false;

        if (changeList.getOnline() != null && currentCard.isOnline() != changeList.getOnline()) {
            log.info("mapping online");
            currentCard.setOnline(changeList.getOnline());
            cachedOperation.setOnline(changeList.getOnline());
            cachedOperation.setOnlineOperation(true);
            changed = true;
        }
        if (changeList.getOverseas() != null && currentCard.isOverseas() != changeList.getOverseas()) {
            log.info("mapping overseas");
            currentCard.setOverseas(changeList.getOverseas());
            cachedOperation.setOverseas(changeList.getOverseas());
            cachedOperation.setOverseasOperation(true);
            changed = true;
        }
        if (changeList.getAtm() != null && currentCard.isAtm() != changeList.getAtm()) {
            log.info("mapping atm");
            currentCard.setAtm(changeList.getAtm());
            cachedOperation.setAtm(changeList.getAtm());
            cachedOperation.setAtmOperation(true);
            changed = true;
        }
        if (limit != null && currentCard.getPerTransactionLimit().compareTo(limit) != 0) {
            log.info("mapping perTransactionLimit");
            currentCard.setPerTransactionLimit(limit);
            cachedOperation.setPerTransactionLimit(limit);
            cachedOperation.setLimitOperation(true);
            changed = true;
        }

        if (!changed) {
            log.info("no control changes for cardId: {}", currentCard.getCardId());
            return true;
        }

        cachedOperation.setRequestedAt(Instant.now());
        cachedOperation.setExpiresAt(Instant.now().plusSeconds(65));
        processingCacheRepository.save(cachedOperation);
        long delay = nextApplyDelaySeconds();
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
        long delay = nextApplyDelaySeconds();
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
