package com.example.old.wc_bank_cms.controller;

import com.example.old.wc_bank_cms.entity.Card;
import com.example.old.wc_bank_cms.repository.CardControlsRepository;
import com.example.old.wc_bank_cms.service.CardService;
import jakarta.annotation.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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

    @GetMapping("/cards/{cmsId}")
    private ResponseEntity<Card> getCard(@PathVariable String cmsId){
        return ResponseEntity.status(200).body(cardService.getCard(cmsId));
    }




}
