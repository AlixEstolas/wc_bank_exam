package com.example.wc_virtual_card_service.repository;

import com.example.wc_virtual_card_service.entity.Card;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface CardRepository extends MongoRepository<Card, String> {

    public Card findByCardId(String cardId);

    boolean existsByCardId(String cardId);
}
