package com.example.old.wc_bank_cms.entity;


import lombok.*;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProcessingCache extends Card{

    private Instant requestedAt;
    private Instant expiresAt;
    private String operation;

}
