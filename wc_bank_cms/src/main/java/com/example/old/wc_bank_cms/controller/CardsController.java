package com.example.old.wc_bank_cms.controller;

import com.example.old.wc_bank_cms.dto.CardResponse;
import com.example.old.wc_bank_cms.dto.ControlsChangeRequest;
import com.example.old.wc_bank_cms.entity.CardStatus;
import com.example.old.wc_bank_cms.service.CardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("cards")
public class CardsController {

    private final CardService cardService;

    public CardsController(CardService cardService) {
        this.cardService = cardService;
    }

    @GetMapping("/{ref}")
    public CardResponse getCard(@PathVariable String ref) {
        return cardService.getCard(ref);
    }

    @PostMapping("/{ref}/lock")
    public CardResponse lockCard(@PathVariable String ref) {
        return cardService.submitStatusChange(ref, CardStatus.LOCKED);
    }

    @PostMapping("/{ref}/unlock")
    public CardResponse unlockCard(@PathVariable String ref) {
        return cardService.submitStatusChange(ref, CardStatus.UNLOCKED);
    }

    @PutMapping("/{ref}/controls")
    public CardResponse changeControls(@PathVariable String ref, @RequestBody ControlsChangeRequest request) {
        return cardService.submitControlsChange(ref, request);
    }
}
