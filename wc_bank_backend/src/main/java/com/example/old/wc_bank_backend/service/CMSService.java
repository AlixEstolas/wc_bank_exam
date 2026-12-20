package com.example.old.wc_bank_backend.service;

import com.example.old.wc_bank_backend.AppConfig;
import com.example.old.wc_bank_backend.entity.Card;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class CMSService {

    @Resource
    private RestClient cmsClient;

    public Card getCard(String cardId){

        return cmsClient.get()
                .uri("/card/{cardId}",cardId)
                .retrieve()
                .body(Card.class);

    }
}
