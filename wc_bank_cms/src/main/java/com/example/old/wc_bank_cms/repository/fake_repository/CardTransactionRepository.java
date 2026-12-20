package com.example.old.wc_bank_cms.repository.fake_repository;

import com.example.old.wc_bank_cms.entity.fake_entities.CardTransaction;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface CardTransactionRepository extends MongoRepository<CardTransaction, String> {

    List<CardTransaction> findByCmsIdOrderByTransactionDateDesc(String cmsId);
}
