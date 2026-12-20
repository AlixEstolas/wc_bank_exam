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

import static com.example.old.wc_bank_cms.support.CmsTestData.CMS_REF_1;
import static com.example.old.wc_bank_cms.support.CmsTestData.CMS_REF_2;
import static com.example.old.wc_bank_cms.support.CmsTestData.CMS_REF_3;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "cms.latency.min=10ms",
        "cms.latency.max=20ms"
})
@Import(MutableClockConfig.class)
class ControlsValidationApiTest {

    private static final String VALID_BODY =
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
    void rejectsNegativeLimit() throws Exception {
        assertRejectedWithoutChanges(
                "{\"online\": true, \"overseas\": false, \"atm\": true, \"perTransactionLimit\": -1}");
        assertRejectedWithoutChanges(
                "{\"online\": true, \"overseas\": false, \"atm\": true, \"perTransactionLimit\": -0.01}");
    }

    @Test
    void rejectsLimitWithMoreThanTwoDecimalPlaces() throws Exception {
        assertRejectedWithoutChanges(
                "{\"online\": true, \"overseas\": false, \"atm\": true, \"perTransactionLimit\": 10.123}");
        assertRejectedWithoutChanges(
                "{\"online\": true, \"overseas\": false, \"atm\": true, \"perTransactionLimit\": 10.500}");
    }

    @Test
    void rejectsNonNumericLimit() throws Exception {
        assertRejectedWithoutChanges(
                "{\"online\": true, \"overseas\": false, \"atm\": true, \"perTransactionLimit\": \"abc\"}");
    }

    @Test
    void rejectsMissingOrWrongTypedFields() throws Exception {
        assertRejectedWithoutChanges(
                "{\"overseas\": false, \"atm\": true, \"perTransactionLimit\": 100.00}");
        assertRejectedWithoutChanges(
                "{\"online\": \"yes\", \"overseas\": false, \"atm\": true, \"perTransactionLimit\": 100.00}");
        assertRejectedWithoutChanges(
                "{\"online\": true, \"overseas\": false, \"atm\": true}");
    }

    @Test
    void acceptsZeroAndTwoDecimalLimits() throws Exception {
        assertAcceptedLimit(CMS_REF_1, "0", "0");
        assertAcceptedLimit(CMS_REF_2, "0.01", "0.01");
        assertAcceptedLimit(CMS_REF_3, "125000.75", "125000.75");
    }

    @Test
    void invalidPayloadIsRejectedBeforePendingConflict() throws Exception {
        ApiClient.Response lock = client.post("/cards/" + CMS_REF_1 + "/lock");
        assertThat(lock.status()).isEqualTo(200);

        ApiClient.Response invalid = client.put("/cards/" + CMS_REF_1 + "/controls",
                "{\"online\": true, \"overseas\": false, \"atm\": true, \"perTransactionLimit\": -5}");
        assertThat(invalid.status()).isEqualTo(400);
        assertThat(invalid.json().get("error").stringValue()).isNotBlank();

        ApiClient.Response conflict = client.put("/cards/" + CMS_REF_1 + "/controls", VALID_BODY);
        assertThat(conflict.status()).isEqualTo(409);
        assertThat(conflict.json().get("error").stringValue()).isNotBlank();

        ApiClient.Response after = client.get("/cards/" + CMS_REF_1);
        assertThat(after.status()).isEqualTo(200);
        assertThat(after.json().get("status").get("value").stringValue()).isEqualTo("LOCKED");
        assertThat(after.json().get("status").get("state").stringValue()).isEqualTo("PENDING");
        assertThat(after.json().get("controls").get("online").get("state").stringValue()).isEqualTo("NONE");
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        assertRejectedWithoutChanges("{\"online\": true, \"overseas\": false, \"atm\": true, \"perTransactionLimit\": }");
    }

    private void assertRejectedWithoutChanges(String body) throws Exception {
        Card cardBefore = mongoTemplate.findById(CMS_REF_1, Card.class);
        List<CardChange> changesBefore = mongoTemplate.findAll(CardChange.class);

        ApiClient.Response response = client.put("/cards/" + CMS_REF_1 + "/controls", body);

        assertThat(response.status()).as("body: %s", body).isEqualTo(400);
        assertThat(response.json()).isNotNull();
        assertThat(response.json().get("error").stringValue()).isNotBlank();
        assertThat(mongoTemplate.findById(CMS_REF_1, Card.class))
                .usingRecursiveComparison()
                .isEqualTo(cardBefore);
        assertThat(mongoTemplate.findAll(CardChange.class))
                .usingRecursiveComparison()
                .isEqualTo(changesBefore);
    }

    private void assertAcceptedLimit(String cmsRef, String submittedLimit, String expected) throws Exception {
        ApiClient.Response response = client.put("/cards/" + cmsRef + "/controls",
                "{\"online\": false, \"overseas\": true, \"atm\": false, \"perTransactionLimit\": "
                        + submittedLimit + "}");

        assertThat(response.status()).as("limit %s", submittedLimit).isEqualTo(200);
        JsonNode limit = response.json().get("controls").get("perTransactionLimit");
        assertThat(limit.get("state").stringValue()).isEqualTo("PENDING");
        assertThat(limit.get("value").isNumber()).isTrue();
        BigDecimal value = limit.get("value").decimalValue();
        assertThat(value).isEqualByComparingTo(expected);
        assertThat(value.scale()).isLessThanOrEqualTo(2);
    }
}
