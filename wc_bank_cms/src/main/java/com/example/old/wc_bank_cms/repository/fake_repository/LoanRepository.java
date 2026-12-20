package com.example.old.wc_bank_cms.repository.fake_repository;

import com.example.old.wc_bank_cms.entity.fake_entities.Loan;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface LoanRepository extends MongoRepository<Loan, String> {

    List<Loan> findByCmsIdOrderByConvertedAtDesc(String cmsId);
}
