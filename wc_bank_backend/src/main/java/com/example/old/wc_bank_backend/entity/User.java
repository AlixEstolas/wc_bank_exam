package com.example.old.wc_bank_backend.entity;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.List;

@Document
@Getter
@Setter
@Builder
public class User {
    @Id
    private String userId;
    private List<String> ownedCards;
    private String username;
}
