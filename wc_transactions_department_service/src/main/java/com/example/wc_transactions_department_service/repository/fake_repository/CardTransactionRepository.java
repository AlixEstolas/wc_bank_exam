package com.example.wc_transactions_department_service.repository.fake_repository;

import com.example.wc_transactions_department_service.entity.fake_entities.CardTransaction;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface CardTransactionRepository extends MongoRepository<CardTransaction, String> {

    List<CardTransaction> findByCmsIdOrderByTransactionDateDesc(String cmsId);
}
