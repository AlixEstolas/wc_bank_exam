package com.example.old.wc_bank_backend.service;

import com.example.old.wc_bank_backend.entity.Card;
import com.example.old.wc_bank_backend.entity.CardControls;
import com.example.old.wc_bank_backend.exception.CardNotFoundException;
import com.example.old.wc_bank_backend.repository.CardRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withAccepted;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CardServiceTest {

    private static final String CARD_ID = "4111111111111111";
    private static final String CMS_ID = "cms-123";
    private static final String CMS_CARD_URL = "http://localhost:8067/cms/card/cards/" + CMS_ID;
    private static final String CMS_CARD_JSON = """
            {
              "cmsId": "cms-123",
              "cardId": "4111111111111111",
              "cardType": "credit",
              "lock": true,
              "online": false,
              "overseas": true,
              "atm": false,
              "perTransactionLimit": 5000.00
            }
            """;

    private CardRepository cardRepository;
    private MockRestServiceServer server;
    private CardService cardService;

    @BeforeEach
    void setUp() {
        cardRepository = mock(CardRepository.class);
        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost:8067");
        server = MockRestServiceServer.bindTo(builder).build();
        cardService = new CardService(builder.build());
        cardService.cardRepository = cardRepository;
        when(cardRepository.findByCardId(CARD_ID))
                .thenReturn(Card.builder().cardId(CARD_ID).cmsId(CMS_ID).build());
    }

    @Test
    void getCardReturnsCurrentStatusAndControls() {
        server.expect(requestTo(CMS_CARD_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(CMS_CARD_JSON, MediaType.APPLICATION_JSON));

        ResponseEntity<Card> response = cardService.getCard(CARD_ID);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Card card = response.getBody();
        assertThat(card).isNotNull();
        assertThat(card.isLock()).isTrue();
        assertThat(card.isOnline()).isFalse();
        assertThat(card.isOverseas()).isTrue();
        assertThat(card.isAtm()).isFalse();
        assertThat(card.getPerTransactionLimit()).isEqualByComparingTo("5000.00");
        server.verify();
    }

    @Test
    void getCardThrowsNotFoundWhenCardIsUnknown() {
        when(cardRepository.findByCardId("unknown")).thenReturn(null);

        assertThatThrownBy(() -> cardService.getCard("unknown"))
                .isInstanceOf(CardNotFoundException.class);
        server.verify();
    }

    @Test
    void getCardThrowsNotFoundWhenCardHasNoCmsId() {
        when(cardRepository.findByCardId("no-cms")).thenReturn(Card.builder().cardId("no-cms").build());

        assertThatThrownBy(() -> cardService.getCard("no-cms"))
                .isInstanceOf(CardNotFoundException.class);
        server.verify();
    }

    @Test
    void getCardThrowsNotFoundWhenCmsReturns404() {
        server.expect(requestTo(CMS_CARD_URL))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).body("Card not found"));

        assertThatThrownBy(() -> cardService.getCard(CARD_ID))
                .isInstanceOf(CardNotFoundException.class);
    }

    @Test
    void lockAndUnlockReturnTrueWhenCmsAcknowledges() {
        server.expect(requestTo(CMS_CARD_URL + "/lock"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withAccepted());
        server.expect(requestTo(CMS_CARD_URL + "/unlock"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withAccepted());

        assertThat(cardService.lockCard(CARD_ID)).isTrue();
        assertThat(cardService.unlockCard(CARD_ID)).isTrue();
        server.verify();
    }

    @Test
    void lockReturnsFalseWhenCmsReportsOperationInProgress() {
        server.expect(requestTo(CMS_CARD_URL + "/lock"))
                .andRespond(withStatus(HttpStatus.CONFLICT));

        assertThat(cardService.lockCard(CARD_ID)).isFalse();
    }

    @Test
    void unlockThrowsNotFoundWhenCmsReturns404() {
        server.expect(requestTo(CMS_CARD_URL + "/unlock"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> cardService.unlockCard(CARD_ID))
                .isInstanceOf(CardNotFoundException.class);
    }

    @Test
    void lockThrowsNotFoundWhenCardIsUnknown() {
        when(cardRepository.findByCardId("unknown")).thenReturn(null);

        assertThatThrownBy(() -> cardService.lockCard("unknown"))
                .isInstanceOf(CardNotFoundException.class);
        server.verify();
    }

    @Test
    void editControlsForwardsPartialPayloadAndReturnsTrueOnAccepted() {
        server.expect(requestTo(CMS_CARD_URL + "/controls"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(content().string(containsString("\"online\":false")))
                .andRespond(withAccepted());

        assertThat(cardService.editCardControls(CARD_ID, controls(false, null, null, null))).isTrue();
        server.verify();
    }

    @Test
    void editControlsReturnsFalseWhenCmsReportsOperationInProgress() {
        server.expect(requestTo(CMS_CARD_URL + "/controls"))
                .andRespond(withStatus(HttpStatus.CONFLICT));

        assertThat(cardService.editCardControls(CARD_ID, controls(true, null, null, null))).isFalse();
    }

    @Test
    void editControlsThrowsNotFoundWhenCmsReturns404() {
        server.expect(requestTo(CMS_CARD_URL + "/controls"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> cardService.editCardControls(CARD_ID, controls(true, null, null, null)))
                .isInstanceOf(CardNotFoundException.class);
    }

    @Test
    void editControlsRejectsLimitBelowMinimum() {
        assertThatThrownBy(() -> cardService.editCardControls(CARD_ID, controls(null, null, null, "99.99")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("perTransactionLimit must be between 100 and 1000000");
        server.verify();
    }

    @Test
    void editControlsRejectsLimitAboveMaximum() {
        assertThatThrownBy(() -> cardService.editCardControls(CARD_ID, controls(null, null, null, "1000000.01")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("perTransactionLimit must be between 100 and 1000000");
        server.verify();
    }

    @Test
    void editControlsRejectsLimitWithMoreThanTwoDecimals() {
        assertThatThrownBy(() -> cardService.editCardControls(CARD_ID, controls(null, null, null, "100.505")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("perTransactionLimit can have at most 2 decimal places");
        server.verify();
    }

    @Test
    void editControlsAcceptsBoundaryAndTwoDecimalLimits() {
        server.expect(requestTo(CMS_CARD_URL + "/controls")).andRespond(withAccepted());
        server.expect(requestTo(CMS_CARD_URL + "/controls")).andRespond(withAccepted());
        server.expect(requestTo(CMS_CARD_URL + "/controls")).andRespond(withAccepted());

        assertThat(cardService.editCardControls(CARD_ID, controls(null, null, null, "100"))).isTrue();
        assertThat(cardService.editCardControls(CARD_ID, controls(null, null, null, "1000000"))).isTrue();
        assertThat(cardService.editCardControls(CARD_ID, controls(null, null, null, "100.500"))).isTrue();
        server.verify();
    }

    private static CardControls controls(Boolean online, Boolean overseas, Boolean atm, String limit) {
        CardControls controls = new CardControls();
        controls.setOnline(online);
        controls.setOverseas(overseas);
        controls.setAtm(atm);
        controls.setPerTransactionLimit(limit == null ? null : new BigDecimal(limit));
        return controls;
    }
}
