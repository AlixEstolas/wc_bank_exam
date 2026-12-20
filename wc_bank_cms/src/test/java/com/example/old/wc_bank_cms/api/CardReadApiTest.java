package com.example.old.wc_bank_cms.api;

import com.example.old.wc_bank_cms.entity.Card;
import com.example.old.wc_bank_cms.entity.CardChange;
import com.example.old.wc_bank_cms.simulation.CmsCallSimulator;
import com.example.old.wc_bank_cms.support.ApiClient;
import com.example.old.wc_bank_cms.support.CmsTestData;
import com.example.old.wc_bank_cms.support.MutableClock;
import com.example.old.wc_bank_cms.support.MutableClockConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.List;

import static com.example.old.wc_bank_cms.support.CmsTestData.APP_CARD_ID_1;
import static com.example.old.wc_bank_cms.support.CmsTestData.CMS_REF_1;
import static com.example.old.wc_bank_cms.support.CmsTestData.CMS_REF_2;
import static com.example.old.wc_bank_cms.support.CmsTestData.CMS_REF_3;
import static com.example.old.wc_bank_cms.support.CmsTestData.CUSTOMER_ID_1;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "cms.latency.min=10ms",
        "cms.latency.max=20ms"
})
@Import(MutableClockConfig.class)
class CardReadApiTest {

    private static final String VALID_CONTROLS_BODY =
            "{\"online\": false, \"overseas\": true, \"atm\": false, \"perTransactionLimit\": 750.25}";

    @LocalServerPort
    private int port;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private MutableClock clock;

    @Autowired
    private CmsCallSimulator simulator;

    private ApiClient client;
    private CmsTestData data;

    @BeforeEach
    void setUp() throws Exception {
        client = new ApiClient(port);
        data = new CmsTestData(mongoTemplate);
        data.wipe();
        data.seed();
        data.reset(clock, simulator);
    }

    @Test
    void readsSeededCardIdentityStatusAndControls() throws Exception {
        ApiClient.Response response = client.get("/cards/" + CMS_REF_1);

        assertThat(response.status()).isEqualTo(200);
        JsonNode json = response.json();
        assertThat(json.get("cmsRef").stringValue()).isEqualTo(CMS_REF_1);
        assertThat(json.get("appCardId").stringValue()).isEqualTo(APP_CARD_ID_1);
        assertThat(json.get("customerId").stringValue()).isEqualTo(CUSTOMER_ID_1);

        assertTextField(json.get("status"), "UNLOCKED", "NONE");

        JsonNode controls = json.get("controls");
        assertBooleanField(controls.get("online"), true, "NONE");
        assertBooleanField(controls.get("overseas"), false, "NONE");
        assertBooleanField(controls.get("atm"), true, "NONE");

        JsonNode limit = controls.get("perTransactionLimit");
        assertThat(limit.get("state").stringValue()).isEqualTo("NONE");
        assertThat(limit.get("value").isNumber()).isTrue();
        BigDecimal limitValue = limit.get("value").decimalValue();
        assertThat(limitValue).isEqualByComparingTo("5000.00");
        assertThat(limitValue.scale()).isLessThanOrEqualTo(2);
    }

    @Test
    void readsLockedAndUnlockedStatuses() throws Exception {
        ApiClient.Response unlocked = client.get("/cards/" + CMS_REF_1);
        assertThat(unlocked.status()).isEqualTo(200);
        assertTextField(unlocked.json().get("status"), "UNLOCKED", "NONE");

        ApiClient.Response locked = client.get("/cards/" + CMS_REF_3);
        assertThat(locked.status()).isEqualTo(200);
        assertTextField(locked.json().get("status"), "LOCKED", "NONE");
    }

    @Test
    void customerWithSeveralCardsGetsSameCustomerIdOnEach() throws Exception {
        ApiClient.Response first = client.get("/cards/" + CMS_REF_1);
        ApiClient.Response second = client.get("/cards/" + CMS_REF_2);

        assertThat(first.status()).isEqualTo(200);
        assertThat(second.status()).isEqualTo(200);

        JsonNode firstCustomerId = first.json().get("customerId");
        JsonNode secondCustomerId = second.json().get("customerId");
        assertThat(firstCustomerId.isTextual()).isTrue();
        assertThat(secondCustomerId.isTextual()).isTrue();
        assertThat(firstCustomerId.stringValue()).isEqualTo(CUSTOMER_ID_1);
        assertThat(secondCustomerId.stringValue()).isEqualTo(CUSTOMER_ID_1);
    }

    @Test
    void unknownCmsReferenceReturns404AndChangesNothing() throws Exception {
        List<Card> cardsBefore = mongoTemplate.findAll(Card.class);

        ApiClient.Response get = client.get("/cards/CMS-9999");
        ApiClient.Response lock = client.post("/cards/CMS-9999/lock");
        ApiClient.Response unlock = client.post("/cards/CMS-9999/unlock");
        ApiClient.Response controls = client.put("/cards/CMS-9999/controls", VALID_CONTROLS_BODY);

        for (ApiClient.Response response : List.of(get, lock, unlock, controls)) {
            assertThat(response.status()).isEqualTo(404);
            assertThat(response.json()).isNotNull();
            assertThat(response.json().get("error").stringValue()).isNotBlank();
        }
        assertThat(mongoTemplate.findAll(Card.class)).usingRecursiveComparison().isEqualTo(cardsBefore);
        assertThat(mongoTemplate.findAll(CardChange.class)).isEmpty();
    }

    @Test
    void appCardIdIsNotAcceptedAsReference() throws Exception {
        Card cardBefore = mongoTemplate.findById(CMS_REF_1, Card.class);

        ApiClient.Response get = client.get("/cards/" + APP_CARD_ID_1);
        ApiClient.Response lock = client.post("/cards/" + APP_CARD_ID_1 + "/lock");
        ApiClient.Response unlock = client.post("/cards/" + APP_CARD_ID_1 + "/unlock");
        ApiClient.Response controls = client.put("/cards/" + APP_CARD_ID_1 + "/controls", VALID_CONTROLS_BODY);

        for (ApiClient.Response response : List.of(get, lock, unlock, controls)) {
            assertThat(response.status()).isEqualTo(404);
            assertThat(response.json()).isNotNull();
            assertThat(response.json().get("error").stringValue()).isNotBlank();
        }
        assertThat(mongoTemplate.findById(CMS_REF_1, Card.class))
                .usingRecursiveComparison()
                .isEqualTo(cardBefore);
        assertThat(mongoTemplate.findAll(CardChange.class)).isEmpty();
    }

    @Test
    void returnsOnlyPrePopulatedCards() throws Exception {
        assertThat(client.get("/cards/" + CMS_REF_1).status()).isEqualTo(200);
        assertThat(client.get("/cards/" + CMS_REF_2).status()).isEqualTo(200);
        assertThat(client.get("/cards/" + CMS_REF_3).status()).isEqualTo(200);

        ApiClient.Response unseeded = client.get("/cards/CMS-0004");
        assertThat(unseeded.status()).isEqualTo(404);
        assertThat(unseeded.json().get("error").stringValue()).isNotBlank();

        assertThat(mongoTemplate.findAll(Card.class)).hasSize(3);
    }

    @Test
    void noProvisioningOperationExists() throws Exception {
        List<Card> cardsBefore = mongoTemplate.findAll(Card.class);
        String newCardBody = """
                {"cmsRef":"CMS-9000","appCardId":"APP-9000","customerId":"CUST-9000","status":"UNLOCKED",
                 "online":true,"overseas":false,"atm":true,"perTransactionLimit":100.00}""";
        String updatedCardBody = """
                {"cmsRef":"CMS-0001","appCardId":"APP-0001","customerId":"CUST-1001","status":"LOCKED",
                 "online":false,"overseas":false,"atm":false,"perTransactionLimit":1.00}""";

        ApiClient.Response create = client.post("/cards", newCardBody);
        ApiClient.Response update = client.put("/cards/" + CMS_REF_1, updatedCardBody);

        assertThat(create.status()).isBetween(400, 499);
        assertThat(update.status()).isBetween(400, 499);
        assertThat(mongoTemplate.findAll(Card.class)).usingRecursiveComparison().isEqualTo(cardsBefore);
        assertThat(mongoTemplate.findAll(CardChange.class)).isEmpty();
    }

    private static void assertTextField(JsonNode field, String expectedValue, String expectedState) {
        assertThat(field).isNotNull();
        assertThat(field.get("value").stringValue()).isEqualTo(expectedValue);
        assertThat(field.get("state").stringValue()).isEqualTo(expectedState);
    }

    private static void assertBooleanField(JsonNode field, boolean expectedValue, String expectedState) {
        assertThat(field).isNotNull();
        assertThat(field.get("value").booleanValue()).isEqualTo(expectedValue);
        assertThat(field.get("state").stringValue()).isEqualTo(expectedState);
    }
}
