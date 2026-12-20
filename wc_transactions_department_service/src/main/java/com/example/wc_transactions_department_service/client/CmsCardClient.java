package com.example.wc_transactions_department_service.client;

import jakarta.annotation.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Objects;
import java.util.Optional;

@Component
public class CmsCardClient {

    public record CmsCard(String cardType) {
    }

    @Resource
    RestClient cmsRestClient;

    public Optional<String> findCardType(String cmsId) {
        try {
            CmsCard card = cmsRestClient.get()
                    .uri("cms/card/cards/{cmsId}", cmsId)
                    .exchange((req, res) -> {
                        if (!res.getStatusCode().is2xxSuccessful()) return null;
                        return res.bodyTo(CmsCard.class);
                    });
            if (Objects.isNull(card) || Objects.isNull(card.cardType())) return Optional.empty();
            return Optional.of(card.cardType());
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Card service unavailable", ex);
        }
    }
}
