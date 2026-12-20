package com.example.old.wc_bank_cms.controller.fake_controller;

import com.example.old.wc_bank_cms.entity.fake_entities.Loan;
import com.example.old.wc_bank_cms.service.fake_service.InstallmentService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@RestController
@RequestMapping("cms/card/cards/{cmsId}/fake-loans")
public class LoanController {

    @Resource
    InstallmentService installmentService;

    @GetMapping
    private ResponseEntity<List<Loan>> getLoans(@PathVariable String cmsId) throws InterruptedException {
        slow();
        List<Loan> loans = installmentService.getLoans(cmsId);
        if (Objects.isNull(loans)) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(loans);
    }

    private static long randomLong() {
        return ThreadLocalRandom.current().nextLong(1, 5);
    }

    private static void slow() throws InterruptedException {
        Duration delay = Duration.ofSeconds(randomLong());
        log.info("Delay for request: {}", delay.getSeconds());
        Thread.sleep(delay);
    }
}
