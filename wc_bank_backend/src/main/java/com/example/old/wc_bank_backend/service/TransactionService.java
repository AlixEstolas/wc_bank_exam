package com.example.old.wc_bank_backend.service;

import com.example.old.wc_bank_backend.entity.Card;
import com.example.old.wc_bank_backend.entity.CardTransaction;
import com.example.old.wc_bank_backend.entity.InstallmentOptionsResponse;
import com.example.old.wc_bank_backend.repository.CardRepository;
import jakarta.annotation.Resource;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;

@Service
public class TransactionService {

    @Resource
    CardRepository cardRepository;

    private final RestClient client;

    public TransactionService(RestClient client) {
        this.client = client;
    }

    public ResponseEntity<List<CardTransaction>> getTransactions(String cardId) {
        String cmsId = getCmsId(cardId);
        if (cmsId == null) return ResponseEntity.notFound().build();

        return client.get()
                .uri("cms/card/cards/{cmsId}/fake-transactions", cmsId)
                .exchange((req, res) -> {
                    if (isNotFound(res.getStatusCode())) {
                        return ResponseEntity.notFound().build();
                    }
                    if (!res.getStatusCode().is2xxSuccessful()) {
                        return ResponseEntity.status(res.getStatusCode()).build();
                    }
                    List<CardTransaction> transactions =
                            res.bodyTo(new ParameterizedTypeReference<List<CardTransaction>>() {});
                    return ResponseEntity.ok(transactions);
                });
    }

    public ResponseEntity<InstallmentOptionsResponse> getInstallmentOptions(String cardId, String transactionId) {
        String cmsId = getCmsId(cardId);
        if (cmsId == null) return ResponseEntity.notFound().build();

        return client.get()
                .uri("cms/card/cards/{cmsId}/fake-transactions/{transactionId}/installment-options", cmsId, transactionId)
                .exchange((req, res) -> {
                    if (isNotFound(res.getStatusCode())) {
                        return ResponseEntity.notFound().build();
                    }
                    if (!res.getStatusCode().is2xxSuccessful()) {
                        return ResponseEntity.status(res.getStatusCode()).build();
                    }
                    InstallmentOptionsResponse options = res.bodyTo(InstallmentOptionsResponse.class);
                    return ResponseEntity.ok(options);
                });
    }

    private boolean isNotFound(HttpStatusCode statusCode) {
        return statusCode.value() == 404;
    }

    private String getCmsId(String cardId) {
        Card existingCard = cardRepository.findByCardId(cardId);
        return existingCard == null ? null : existingCard.getCmsId();
    }
}
