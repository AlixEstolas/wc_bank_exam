package com.example.wc_virtual_card_service.repository;

import com.example.wc_virtual_card_service.entity.User;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface UserRepository extends MongoRepository<User, String> {
}
