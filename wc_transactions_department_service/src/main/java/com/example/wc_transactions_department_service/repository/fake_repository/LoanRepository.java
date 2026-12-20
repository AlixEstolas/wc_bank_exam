package com.example.wc_transactions_department_service.repository.fake_repository;

import com.example.wc_transactions_department_service.entity.fake_entities.Loan;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface LoanRepository extends MongoRepository<Loan, String> {

    List<Loan> findByCmsIdOrderByConvertedAtDesc(String cmsId);
}
