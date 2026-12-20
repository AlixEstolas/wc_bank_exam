package com.example.old.wc_bank_backend.service;

import com.example.old.wc_bank_backend.entity.Card;
import com.example.old.wc_bank_backend.repository.CardRepository;
import jakarta.annotation.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.SocketTimeoutException;

@Service
public class CardService {

    @Resource
    CardRepository cardRepository;

    private final RestClient client;

    public CardService(RestClient client) {   // matches the @Bean type
        this.client = client;
    }

    private String getCardCmsId(String cardId) {
        Card existingCard = cardRepository.findByCardId(cardId);

        return existingCard.getCmsId();
    }

    @Retryable(
            includes = {SocketTimeoutException.class},
            maxRetries = 1,          // 1 initial + 3 retries = 4 attempts
            delay = 500,             // ms before first retry
            multiplier = 1,          // exponential: 500, 1000, 2000
            maxDelay = 7000,
            jitter = 100)
    public Card getCard(String cardId) {
        String cmsId = getCardCmsId(cardId);
        return client.get().uri("cms/card/cards/{cmsId}", cmsId).retrieve().body(Card.class);
    }

    public boolean lockCard(String cardId) {
        String cmsId = getCardCmsId(cardId);
        ResponseEntity<Void> response = client
                .post()
                .uri("cms/card/cards/{cmsId}/lock", cmsId)
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).build());

        return response.getStatusCode().value() == 202;
    }


}
