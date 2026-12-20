package com.example.old.wc_bank_cms.controller;

import com.example.old.wc_bank_cms.entity.Card;
import com.example.old.wc_bank_cms.repository.CardControlsRepository;
import com.example.old.wc_bank_cms.service.CardService;
import jakarta.annotation.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("cms/card")
public class CardControlController {

    @Resource
    CardService cardService;


    @PostMapping("createTestCard")
    private ResponseEntity<String> createTestCard(){
        Card card = cardService.createTestCard();
        return ResponseEntity.status(200).body(card.getCardId());
    }




}
