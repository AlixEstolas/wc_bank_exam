package com.example.old.wc_bank_backend.service;

import com.example.old.wc_bank_backend.entity.VirtualCardRequest;
import com.example.old.wc_bank_backend.entity.VirtualCardResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Service
public class VirtualCardService {

    private final RestClient client;

    @Autowired
    public VirtualCardService(
            @Value("${app.virtual-card.base-url:http://localhost:8072}") String virtualCardBaseUrl) {
        this(createClient(virtualCardBaseUrl));
    }

    VirtualCardService(RestClient client) {
        this.client = client;
    }

    public ResponseEntity<VirtualCardResponse> createVirtualCard(String userId, String parentCardId) {
        return client.post()
                .uri("user/{userId}/virtual-card", userId)
                .body(new VirtualCardRequest(parentCardId))
                .exchange((req, res) -> {
                    HttpStatusCode status = res.getStatusCode();
                    if (status.is2xxSuccessful()) {
                        return ResponseEntity.status(status).body(res.bodyTo(VirtualCardResponse.class));
                    }
                    return ResponseEntity.status(status).build();
                });
    }

    private static RestClient createClient(String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(4));

        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }
}
