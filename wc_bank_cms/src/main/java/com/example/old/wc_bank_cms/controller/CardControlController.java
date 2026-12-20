package com.example.old.wc_bank_cms.controller;

import com.example.old.wc_bank_cms.entity.Card;
import com.example.old.wc_bank_cms.entity.CardControls;
import com.example.old.wc_bank_cms.entity.ProcessingCache;
import com.example.old.wc_bank_cms.service.CardService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@RestController
@RequestMapping("cms/card")
public class CardControlController {

    @Resource
    CardService cardService;


    @PostMapping("createTestCard")
    private ResponseEntity<String> createTestCard() {
        Card card = cardService.createTestCard();
        return ResponseEntity.status(200).body(card.getCardId());
    }

    @GetMapping("/cards/{cmsId}")
    private ResponseEntity<Card> getCard(@PathVariable String cmsId) throws InterruptedException {
        slow();
        Card card = cardService.getCard(cmsId);
        ProcessingCache processingCache = cardService.getProcessingCache(cmsId);
        return ResponseEntity
                .status(200)
                .header("pendingOnline", Objects.nonNull(processingCache)
                        ? String.valueOf(processingCache.isOnlineOperation()) : "false",
                        Objects.nonNull(processingCache) ? "new value: " + processingCache.isOnline() : "")
                .header("pendingLock", Objects.nonNull(processingCache)
                        ? String.valueOf(processingCache.isLockOperation()) : "false",
                        Objects.nonNull(processingCache) ? "new value: " + processingCache.isLock() : "")
                .header("pendingOverseas", Objects.nonNull(processingCache)
                        ? String.valueOf(processingCache.isOverseasOperation()) : "false",
                        Objects.nonNull(processingCache) ? "new value: " + processingCache.isOverseas() : "")
                .header("pendingAtm", Objects.nonNull(processingCache)
                        ? String.valueOf(processingCache.isAtmOperation()) : "false",
                        Objects.nonNull(processingCache) ? "new value: " + processingCache.isAtm() : "")
                .header("pendingLimit", Objects.nonNull(processingCache)
                        ? String.valueOf(processingCache.isLimitOperation()) : "false",
                        Objects.nonNull(processingCache) ? "new value: " + processingCache.getPerTransactionLimit() : "")
                .body(card);
    }

    @PostMapping("/cards/{cmsId}/lock")
    private ResponseEntity<String> lockCard(@PathVariable String cmsId) throws InterruptedException {
        slow();
        boolean lockReceived = cardService.lockCard(cmsId);
        return ResponseEntity
                .status(lockReceived ? 202 : 409)
                .body(lockReceived ? "Lock command received" : "A previous operation is still ongoing");
    }

    @PostMapping("/cards/{cmsId}/unlock")
    private ResponseEntity<String> unlockCard(@PathVariable String cmsId) throws InterruptedException {
        slow();
        boolean lockReceived = cardService.unlockCard(cmsId);
        return ResponseEntity
                .status(lockReceived ? 202 : 409)
                .body(lockReceived ? "unlock command received" : "A previous operation is still ongoing");
    }

    @PutMapping("/cards/{cmsId}/controls")
    private ResponseEntity<String> editCardControls(@PathVariable String cmsId, @RequestBody CardControls changeList) throws InterruptedException {
        slow();
        boolean editReceived = cardService.editCardControls(cmsId, changeList);
        return ResponseEntity
                .status(editReceived ? 202 : 409)
                .body(editReceived ? "edit command received" : "A previous operation is still ongoing");
    }


    private static long randomLong() {
        return ThreadLocalRandom.current().nextLong(1, 5);
    }


    private static void slow() throws InterruptedException {
        Duration delay = Duration.ofSeconds(randomLong());
        log.info("Delay for request: {}", delay.getSeconds());
        Thread.sleep(delay);
        ResponseEntity.ok("done");
    }

}
