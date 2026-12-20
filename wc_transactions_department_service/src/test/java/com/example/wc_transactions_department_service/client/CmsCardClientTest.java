package com.example.wc_transactions_department_service.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.net.SocketTimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CmsCardClientTest {

    private static final String CMS_CARD_URL = "http://localhost:8067/cms/card/cards/cms-1";

    private MockRestServiceServer server;
    private CmsCardClient cmsCardClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost:8067");
        server = MockRestServiceServer.bindTo(builder).build();
        cmsCardClient = new CmsCardClient();
        cmsCardClient.cmsRestClient = builder.build();
    }

    @Test
    void returnsCardTypeWhenCmsKnowsTheCard() {
        server.expect(requestTo(CMS_CARD_URL))
                .andRespond(withSuccess("{\"cardType\":\"credit\"}", MediaType.APPLICATION_JSON));

        assertThat(cmsCardClient.findCardType("cms-1")).contains("credit");
        server.verify();
    }

    @Test
    void returnsEmptyWhenCmsDoesNotKnowTheCard() {
        server.expect(requestTo(CMS_CARD_URL))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).body("Card not found"));

        assertThat(cmsCardClient.findCardType("cms-1")).isEmpty();
        server.verify();
    }

    @Test
    void mapsCmsTimeoutTo503() {
        server.expect(requestTo(CMS_CARD_URL))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));

        assertThatThrownBy(() -> cmsCardClient.findCardType("cms-1"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode())
                        .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        server.verify();
    }
}
