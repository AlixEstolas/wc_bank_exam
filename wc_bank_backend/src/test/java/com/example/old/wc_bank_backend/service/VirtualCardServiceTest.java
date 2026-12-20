package com.example.old.wc_bank_backend.service;

import com.example.old.wc_bank_backend.entity.VirtualCardResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class VirtualCardServiceTest {

    private static final String USER_ID = "user-1";
    private static final String PARENT_CARD_ID = "4111111111111111";
    private static final String VIRTUAL_CARD_URL = "http://localhost:8072/user/" + USER_ID + "/virtual-card";
    private static final String VIRTUAL_CARD_JSON = """
            {
              "cmsId": "cms-virtual",
              "cardId": "4000000000000002",
              "cardType": "credit",
              "lock": false,
              "online": true,
              "overseas": true,
              "atm": false,
              "perTransactionLimit": 5000.00,
              "parentCard": "4111111111111111",
              "expiry": "12/29",
              "cardholderName": "ASTRID LINDQVIST",
              "cvv": "123"
            }
            """;

    private MockRestServiceServer server;
    private VirtualCardService virtualCardService;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost:8072");
        server = MockRestServiceServer.bindTo(builder).build();
        virtualCardService = new VirtualCardService(builder.build());
    }

    @Test
    void forwardsRequestAndReturns201WithBody() {
        server.expect(requestTo(VIRTUAL_CARD_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"parentCardId\":\"" + PARENT_CARD_ID + "\"}"))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(VIRTUAL_CARD_JSON));

        ResponseEntity<VirtualCardResponse> response =
                virtualCardService.createVirtualCard(USER_ID, PARENT_CARD_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        VirtualCardResponse body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.cmsId()).isEqualTo("cms-virtual");
        assertThat(body.cardId()).isEqualTo("4000000000000002");
        assertThat(body.lock()).isFalse();
        assertThat(body.online()).isTrue();
        assertThat(body.overseas()).isTrue();
        assertThat(body.atm()).isFalse();
        assertThat(body.perTransactionLimit()).isEqualByComparingTo("5000.00");
        assertThat(body.parentCard()).isEqualTo(PARENT_CARD_ID);
        assertThat(body.expiry()).isEqualTo("12/29");
        assertThat(body.cardholderName()).isEqualTo("ASTRID LINDQVIST");
        assertThat(body.cvv()).isEqualTo("123");
        server.verify();
    }

    @Test
    void forwards400ForBlankParentCard() {
        server.expect(requestTo(VIRTUAL_CARD_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"parentCardId\":\"  \"}"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST));

        ResponseEntity<VirtualCardResponse> response =
                virtualCardService.createVirtualCard(USER_ID, "  ");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        server.verify();
    }

    @Test
    void forwards404ForUnknownUserOrForeignParent() {
        server.expect(requestTo(VIRTUAL_CARD_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        ResponseEntity<VirtualCardResponse> response =
                virtualCardService.createVirtualCard(USER_ID, PARENT_CARD_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        server.verify();
    }
}
