package com.example.old.wc_bank_backend.service;

import com.example.old.wc_bank_backend.entity.Card;
import com.example.old.wc_bank_backend.entity.CardControls;
import com.example.old.wc_bank_backend.exception.CardNotFoundException;
import com.example.old.wc_bank_backend.repository.CardRepository;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.util.Objects;

@Slf4j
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
        if (Objects.isNull(existingCard) || Objects.isNull(existingCard.getCmsId())) {
            throw new CardNotFoundException(cardId);
        }
        return existingCard.getCmsId();
    }

    @Retryable(
            includes = {SocketTimeoutException.class},
            maxRetries = 1,
            delay = 500,
            multiplier = 1,
            maxDelay = 6500,
            jitter = 100)
    public ResponseEntity<Card> getCard(String cardId) {
        String cmsId = getCardCmsId(cardId);
        try {
            return client
                    .get()
                    .uri("cms/card/cards/{cmsId}", cmsId)
                    .retrieve()
                    .toEntity(Card.class);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 404) {
                throw new CardNotFoundException(cardId);
            }
            throw ex;
        }
    }

    public boolean lockCard(String cardId) {
        String cmsId = getCardCmsId(cardId);
        String operation = "lock";
        return lockOperation(cardId, cmsId, operation);
    }

    public boolean unlockCard(String cardId) {
        String cmsId = getCardCmsId(cardId);
        String operation = "unlock";
        return lockOperation(cardId, cmsId, operation);
    }

    public boolean editCardControls(String cardId, CardControls changeList) {
        BigDecimal limit = changeList.getPerTransactionLimit();
        if (limit != null && (limit.compareTo(new BigDecimal("100")) < 0 || limit.compareTo(new BigDecimal("1000000")) > 0)) {
            throw new IllegalArgumentException("perTransactionLimit must be between 100 and 1000000");
        }
        if (limit != null && limit.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("perTransactionLimit can have at most 2 decimal places");
        }
        String cmsId = getCardCmsId(cardId);
        ResponseEntity<Void> response = client
                .put()
                .uri("cms/card/cards/{cmsId}/controls", cmsId)
                .body(changeList)
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).headers(res.getHeaders()).build());
        if (response.getStatusCode().value() == 404) {
            throw new CardNotFoundException(cardId);
        }
        return response.getStatusCode().value() == 202;
    }

    private boolean lockOperation(String cardId, String cmsId, String operation) {
        ResponseEntity<Void> response = client
                .post()
                .uri("cms/card/cards/{cmsId}/{operation}", cmsId, operation)
                .exchange((req, res) -> ResponseEntity.status(res.getStatusCode()).build());

        if (response.getStatusCode().value() == 404) {
            throw new CardNotFoundException(cardId);
        }
        return response.getStatusCode().value() == 202;
    }

}
