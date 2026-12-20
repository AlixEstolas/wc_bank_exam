package com.example.old.wc_bank_backend.controller;


import com.example.old.wc_bank_backend.entity.Card;
import com.example.old.wc_bank_backend.service.CardService;
import jakarta.annotation.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("cards")
public class CardsController {

    @Resource
    private CardService cardService;



    @GetMapping("{cardId}")
    private ResponseEntity<Card> getCard(@PathVariable String cardId){

        return ResponseEntity.status(200).body(cardService.getCard(cardId));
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
    private ResponseEntity<String> editCardControls(@PathVariable String cardId, @RequestBody String changeList) {
        boolean editAcknowledged = cardService.editCardControls(cardId, changeList);
        return ResponseEntity.status(editAcknowledged ? 202 : 409).build();
    }


}
