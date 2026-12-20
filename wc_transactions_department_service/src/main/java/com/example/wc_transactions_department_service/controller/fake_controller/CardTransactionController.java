package com.example.wc_transactions_department_service.controller.fake_controller;

import com.example.wc_transactions_department_service.entity.fake_entities.CardTransaction;
import com.example.wc_transactions_department_service.entity.fake_entities.InstallmentOptionsResponse;
import com.example.wc_transactions_department_service.entity.fake_entities.InstallmentRequest;
import com.example.wc_transactions_department_service.service.fake_service.InstallmentService;
import com.example.wc_transactions_department_service.service.fake_service.TransactionService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@RestController
@RequestMapping("card/cards/{cmsId}/fake-transactions")
public class CardTransactionController {

    @Resource
    TransactionService transactionService;
    @Resource
    InstallmentService installmentService;

    @GetMapping
    private ResponseEntity<List<CardTransaction>> getTransactions(@PathVariable String cmsId) throws InterruptedException {
        slow();
        List<CardTransaction> transactions = transactionService.getTransactions(cmsId);
        if (Objects.isNull(transactions)) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(transactions);
    }

    @GetMapping("{transactionId}/installment-options")
    private ResponseEntity<InstallmentOptionsResponse> getInstallmentOptions(
            @PathVariable String cmsId, @PathVariable String transactionId) throws InterruptedException {
        slow();
        InstallmentOptionsResponse options = installmentService.getOptions(cmsId, transactionId);
        if (Objects.isNull(options)) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(options);
    }

    @PostMapping("{transactionId}/installments")
    private ResponseEntity<?> convertToInstallment(
            @PathVariable String cmsId, @PathVariable String transactionId,
            @RequestBody InstallmentRequest request) throws InterruptedException {
        slow();
        InstallmentService.ConversionResult result =
                installmentService.convert(cmsId, transactionId, request.termMonths());
        if (Objects.nonNull(result.loan())) {
            return ResponseEntity.status(result.status()).body(result.loan());
        }
        return ResponseEntity.status(result.status()).body(result.message());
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
