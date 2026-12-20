package com.example.old.wc_bank_backend.controller;


import com.example.old.wc_bank_backend.entity.Card;
import com.example.old.wc_bank_backend.entity.CardControls;
import com.example.old.wc_bank_backend.entity.CardTransaction;
import com.example.old.wc_bank_backend.entity.InstallmentOptionsResponse;
import com.example.old.wc_bank_backend.entity.InstallmentRequest;
import com.example.old.wc_bank_backend.entity.Loan;
import com.example.old.wc_bank_backend.entity.User;
import com.example.old.wc_bank_backend.exception.CardNotFoundException;
import com.example.old.wc_bank_backend.repository.UserRepository;
import com.example.old.wc_bank_backend.service.CardService;
import com.example.old.wc_bank_backend.service.TransactionService;
import jakarta.annotation.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("cards")
public class CardsController {

    @Resource
    private CardService cardService;
    @Resource
    private TransactionService transactionService;
    @Resource
    private UserRepository userRepository;

    private void requireOwnership(String customerId, String cardId) {
        if (customerId == null || customerId.isBlank()) {
            throw new IllegalArgumentException("X-Customer-Id header is required");
        }
        User user = userRepository.findById(customerId)
                .orElseThrow(() -> new CardNotFoundException(cardId));
        if (user.getOwnedCards() == null || !user.getOwnedCards().contains(cardId)) {
            throw new CardNotFoundException(cardId);
        }
    }

    @GetMapping("{cardId}")
    private ResponseEntity<Card> getCard(@PathVariable String cardId,
            @RequestHeader(value = "X-Customer-Id", required = false) String customerId) {
        requireOwnership(customerId, cardId);
        return cardService.getCard(cardId);
    }

    @PostMapping("{cardId}/lock")
    private ResponseEntity<Void> lockCard(@PathVariable String cardId,
            @RequestHeader(value = "X-Customer-Id", required = false) String customerId) {
        requireOwnership(customerId, cardId);
        boolean lockAcknowledged = cardService.lockCard(cardId);
        return ResponseEntity.status(lockAcknowledged ? 202 : 409).build();
    }

    @PostMapping("{cardId}/unlock")
    private ResponseEntity<Void> unlockCard(@PathVariable String cardId,
            @RequestHeader(value = "X-Customer-Id", required = false) String customerId) {
        requireOwnership(customerId, cardId);
        boolean lockAcknowledged = cardService.unlockCard(cardId);
        return ResponseEntity.status(lockAcknowledged ? 202 : 409).build();
    }

    @PutMapping("{cardId}/controls")
    private ResponseEntity<String> editCardControls(@PathVariable String cardId,
            @RequestHeader(value = "X-Customer-Id", required = false) String customerId,
            @RequestBody CardControls changeList) {
        requireOwnership(customerId, cardId);
        boolean editAcknowledged = cardService.editCardControls(cardId, changeList);
        return ResponseEntity.status(editAcknowledged ? 202 : 409).build();
    }

    @GetMapping("{cardId}/fake-transactions")
    private ResponseEntity<List<CardTransaction>> getTransactions(@PathVariable String cardId,
            @RequestHeader(value = "X-Customer-Id", required = false) String customerId) {
        requireOwnership(customerId, cardId);
        return transactionService.getTransactions(cardId);
    }

    @GetMapping("{cardId}/fake-transactions/{transactionId}/installment-options")
    private ResponseEntity<InstallmentOptionsResponse> getInstallmentOptions(
            @PathVariable String cardId, @PathVariable String transactionId,
            @RequestHeader(value = "X-Customer-Id", required = false) String customerId) {
        requireOwnership(customerId, cardId);
        return transactionService.getInstallmentOptions(cardId, transactionId);
    }

    @PostMapping("{cardId}/fake-transactions/{transactionId}/installments")
    private ResponseEntity<Loan> convertInstallment(
            @PathVariable String cardId, @PathVariable String transactionId,
            @RequestHeader(value = "X-Customer-Id", required = false) String customerId,
            @RequestBody InstallmentRequest request) {
        requireOwnership(customerId, cardId);
        return transactionService.convertInstallment(cardId, transactionId, request);
    }

    @GetMapping("{cardId}/fake-loans")
    private ResponseEntity<List<Loan>> getLoans(@PathVariable String cardId,
            @RequestHeader(value = "X-Customer-Id", required = false) String customerId) {
        requireOwnership(customerId, cardId);
        return transactionService.getLoans(cardId);
    }


}
