package com.example.old.wc_bank_backend.service;

import com.example.old.wc_bank_backend.entity.User;
import com.example.old.wc_bank_backend.repository.UserRepository;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class UserService {

    @Resource
    UserRepository userRepository;

    RestClient client = RestClient.create("http://localhost:8067");

    public User createUser() {
        List<String> newCards = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            newCards.add(
                    client.post().uri("cms/card/createTestCard").retrieve().body(String.class)
            );
        }

        return userRepository.save(
                User.builder()
                        .userId(UUID.randomUUID().toString().substring(0, 6))
                        .ownedCards(newCards)
                        .build()
        );
    }
}
