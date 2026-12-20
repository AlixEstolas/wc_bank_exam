package com.example.old.wc_bank_cms.repository;

import com.example.old.wc_bank_cms.entity.CardChange;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface CardChangeRepository extends MongoRepository<CardChange, String> {
}
