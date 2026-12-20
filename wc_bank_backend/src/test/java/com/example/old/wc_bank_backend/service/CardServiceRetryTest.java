package com.example.old.wc_bank_backend.service;

import com.example.old.wc_bank_backend.entity.Card;
import com.example.old.wc_bank_backend.repository.CardRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.net.SocketTimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@SpringJUnitConfig(CardServiceRetryTest.Config.class)
class CardServiceRetryTest {

    private static final String CARD_ID = "4111111111111111";
    private static final String CMS_ID = "cms-123";
    private static final String CMS_CARD_URL = "http://localhost:8067/cms/card/cards/" + CMS_ID;

    @Configuration
    @EnableResilientMethods
    static class Config {

        @Bean
        RestClient.Builder restClientBuilder() {
            return RestClient.builder().baseUrl("http://localhost:8067");
        }

        @Bean
        MockRestServiceServer mockRestServiceServer(RestClient.Builder builder) {
            return MockRestServiceServer.bindTo(builder).build();
        }

        @Bean
        RestClient restClient(RestClient.Builder builder, MockRestServiceServer server) {
            return builder.build();
        }

        @Bean
        CardService cardService(RestClient restClient) {
            return new CardService(restClient);
        }
    }

    @MockitoBean
    CardRepository cardRepository;
    @Autowired
    MockRestServiceServer server;
    @Autowired
    CardService cardService;

    @BeforeEach
    void resetServer() {
        server.reset();
    }

    @Test
    void readTimeoutIsRetriedOnceAndSucceedsOnSecondAttempt() {
        when(cardRepository.findByCardId(CARD_ID))
                .thenReturn(Card.builder().cardId(CARD_ID).cmsId(CMS_ID).build());
        server.expect(requestTo(CMS_CARD_URL))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));
        server.expect(requestTo(CMS_CARD_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"cmsId":"cms-123","cardId":"4111111111111111","cardType":"credit","lock":false,
                         "online":true,"overseas":false,"atm":true,"perTransactionLimit":1500.00}
                        """, MediaType.APPLICATION_JSON));

        ResponseEntity<Card> response = cardService.getCard(CARD_ID);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCardId()).isEqualTo(CARD_ID);
        server.verify();
    }

    @Test
    void readIsAttemptedAtMostTwiceWhenCmsKeepsTimingOut() {
        when(cardRepository.findByCardId(CARD_ID))
                .thenReturn(Card.builder().cardId(CARD_ID).cmsId(CMS_ID).build());
        server.expect(requestTo(CMS_CARD_URL))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));
        server.expect(requestTo(CMS_CARD_URL))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));

        assertThatThrownBy(() -> cardService.getCard(CARD_ID))
                .isInstanceOf(ResourceAccessException.class);
        server.verify();
    }

    @Test
    void writeTimeoutIsNotRetried() {
        when(cardRepository.findByCardId(CARD_ID))
                .thenReturn(Card.builder().cardId(CARD_ID).cmsId(CMS_ID).build());
        server.expect(requestTo(CMS_CARD_URL + "/lock"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));

        assertThatThrownBy(() -> cardService.lockCard(CARD_ID))
                .isInstanceOf(ResourceAccessException.class);
        server.verify();
    }
}
