package com.example.old.wc_bank_backend.service;

import com.example.old.wc_bank_backend.entity.*;
import com.example.old.wc_bank_backend.repository.CardRepository;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;

@Service
public class TransactionService {

    @Resource
    CardRepository cardRepository;

    private final RestClient client;

    public TransactionService(
            @Value("${app.transactions.base-url:http://localhost:8070}") String transactionsBaseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(6));

        this.client = RestClient.builder()
                .baseUrl(transactionsBaseUrl)
                .requestFactory(factory)
                .build();
    }

    public ResponseEntity<List<CardTransaction>> getTransactions(String cardId) {
        String cmsId = getCmsId(cardId);
        if (cmsId == null) return ResponseEntity.notFound().build();

        return client.get()
                .uri("card/cards/{cmsId}/fake-transactions", cmsId)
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
                .uri("card/cards/{cmsId}/fake-transactions/{transactionId}/installment-options", cmsId, transactionId)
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

    public ResponseEntity<Loan> convertInstallment(String cardId, String transactionId, InstallmentRequest request) {
        String cmsId = getCmsId(cardId);
        if (cmsId == null) return ResponseEntity.notFound().build();

        return client.post()
                .uri("card/cards/{cmsId}/fake-transactions/{transactionId}/installments", cmsId, transactionId)
                .body(request)
                .exchange((req, res) -> {
                    HttpStatusCode status = res.getStatusCode();
                    if (status.value() == 201 || status.is2xxSuccessful()) {
                        return ResponseEntity.status(201).body(res.bodyTo(Loan.class));
                    }
                    if (isNotFound(status)) {
                        return ResponseEntity.notFound().build();
                    }
                    return ResponseEntity.status(status).build();
                });
    }

    public ResponseEntity<List<Loan>> getLoans(String cardId) {
        String cmsId = getCmsId(cardId);
        if (cmsId == null) return ResponseEntity.notFound().build();

        return client.get()
                .uri("card/cards/{cmsId}/fake-loans", cmsId)
                .exchange((req, res) -> {
                    if (isNotFound(res.getStatusCode())) {
                        return ResponseEntity.notFound().build();
                    }
                    if (!res.getStatusCode().is2xxSuccessful()) {
                        return ResponseEntity.status(res.getStatusCode()).build();
                    }
                    List<Loan> loans = res.bodyTo(new ParameterizedTypeReference<List<Loan>>() {});
                    return ResponseEntity.ok(loans);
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
