package com.example.old.wc_bank_backend.controller;


import com.example.old.wc_bank_backend.entity.Card;
import com.example.old.wc_bank_backend.entity.CardControls;
import com.example.old.wc_bank_backend.entity.CardTransaction;
import com.example.old.wc_bank_backend.entity.InstallmentOptionsResponse;
import com.example.old.wc_bank_backend.entity.InstallmentRequest;
import com.example.old.wc_bank_backend.entity.Loan;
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



    @GetMapping("{cardId}")
    private ResponseEntity<Card> getCard(@PathVariable String cardId){
        return cardService.getCard(cardId);
    }

    @PostMapping("{cardId}/lock")
    private ResponseEntity<Void> lockCard(@PathVariable String cardId){
        boolean lockAcknowledged = cardService.lockCard(cardId);
        return ResponseEntity.status(lockAcknowledged ? 202 : 409).build();
    }

    @PostMapping("{cardId}/unlock")
    private ResponseEntity<Void> unlockCard(@PathVariable String cardId){
        boolean lockAcknowledged = cardService.unlockCard(cardId);
        return ResponseEntity.status(lockAcknowledged ? 202 : 409).build();
    }

    @PutMapping("{cardId}/controls")
    private ResponseEntity<String> editCardControls(@PathVariable String cardId, @RequestBody CardControls changeList) {
        boolean editAcknowledged = cardService.editCardControls(cardId, changeList);
        return ResponseEntity.status(editAcknowledged ? 202 : 409).build();
    }

    @GetMapping("{cardId}/fake-transactions")
    private ResponseEntity<List<CardTransaction>> getTransactions(@PathVariable String cardId) {
        return transactionService.getTransactions(cardId);
    }

    @GetMapping("{cardId}/fake-transactions/{transactionId}/installment-options")
    private ResponseEntity<InstallmentOptionsResponse> getInstallmentOptions(
            @PathVariable String cardId, @PathVariable String transactionId) {
        return transactionService.getInstallmentOptions(cardId, transactionId);
    }

    @PostMapping("{cardId}/fake-transactions/{transactionId}/installments")
    private ResponseEntity<Loan> convertInstallment(
            @PathVariable String cardId, @PathVariable String transactionId,
            @RequestBody InstallmentRequest request) {
        return transactionService.convertInstallment(cardId, transactionId, request);
    }

    @GetMapping("{cardId}/fake-loans")
    private ResponseEntity<List<Loan>> getLoans(@PathVariable String cardId) {
        return transactionService.getLoans(cardId);
    }


}
