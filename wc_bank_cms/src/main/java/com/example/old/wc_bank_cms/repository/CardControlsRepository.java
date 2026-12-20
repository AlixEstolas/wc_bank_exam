package com.example.old.wc_bank_cms.repository;

import com.example.old.wc_bank_cms.entity.Card;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface CardControlsRepository extends MongoRepository<Card, String> {

    boolean existsByCardId(String cardId);

}
