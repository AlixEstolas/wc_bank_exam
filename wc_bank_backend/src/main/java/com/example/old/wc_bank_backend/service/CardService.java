package com.example.old.wc_bank_backend.service;

import com.example.old.wc_bank_backend.entity.Card;
import com.example.old.wc_bank_backend.repository.CardRepository;
import jakarta.annotation.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class CardService {

    @Resource
    CardRepository cardRepository;

    RestClient client = RestClient.create("http://localhost:8067");

    private String getCardCmsId(String cardId) {
        Card existingCard = cardRepository.findByCardId(cardId);

        return existingCard.getCmsId();
    }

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
