package com.example.old.wc_bank_cms.entity;


import lombok.*;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document
@Getter
@Setter
@NoArgsConstructor
public class ProcessingCache extends Card{

    private Instant requestedAt;
    private Instant expiresAt;
    private boolean lockOperation = false;
    private boolean overseasOperation = false;
    private boolean atmOperation= false;
    private boolean onlineOperation= false;
    private boolean limitOperation= false;

}
