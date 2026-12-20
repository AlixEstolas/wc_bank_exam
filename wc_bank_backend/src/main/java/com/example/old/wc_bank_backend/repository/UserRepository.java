package com.example.old.wc_bank_backend.repository;

import com.example.old.wc_bank_backend.entity.User;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface UserRepository extends MongoRepository<User, String> {
}
