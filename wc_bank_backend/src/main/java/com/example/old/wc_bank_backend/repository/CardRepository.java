package com.example.old.wc_bank_backend.repository;

import com.example.old.wc_bank_backend.entity.Card;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface CardRepository extends MongoRepository<Card, String> {

    public Card findByCardId(String cardId);

    boolean existsByCardId(String cardId);
}
