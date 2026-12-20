package com.example.old.wc_bank_cms.api;

import com.example.old.wc_bank_cms.entity.Card;
import com.example.old.wc_bank_cms.entity.CardChange;
import com.example.old.wc_bank_cms.entity.CardStatus;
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

import java.net.http.HttpTimeoutException;
import java.time.Duration;

import static com.example.old.wc_bank_cms.support.CmsTestData.CMS_REF_1;
import static com.example.old.wc_bank_cms.support.CmsTestData.CMS_REF_3;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "cms.latency.min=10ms",
        "cms.latency.max=20ms"
})
@Import(MutableClockConfig.class)
class PendingChangeApiTest {

    private static final String CONTROLS_BODY =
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
    void setUp() {
        client = new ApiClient(port);
        data = new CmsTestData(mongoTemplate);
        data.wipe();
        data.seed();
        data.reset(clock, simulator);
    }

    @Test
    void lockIsAcceptedImmediatelyAndReportedPending() throws Exception {
        ApiClient.Response lock = client.post("/cards/" + CMS_REF_1 + "/lock");

        assertThat(lock.status()).isEqualTo(200);
        assertStatus(lock.json(), "LOCKED", "PENDING");
        assertControls(lock.json(), true, false, true, "5000.00", "NONE");

        ApiClient.Response get = client.get("/cards/" + CMS_REF_1);

        assertThat(get.status()).isEqualTo(200);
        assertStatus(get.json(), "LOCKED", "PENDING");
        assertControls(get.json(), true, false, true, "5000.00", "NONE");
        assertThat(mongoTemplate.findById(CMS_REF_1, Card.class).getStatus()).isEqualTo(CardStatus.UNLOCKED);
    }

    @Test
    void unlockIsReportedPendingThenApplied() throws Exception {
        ApiClient.Response unlock = client.post("/cards/" + CMS_REF_3 + "/unlock");

        assertThat(unlock.status()).isEqualTo(200);
        assertStatus(unlock.json(), "UNLOCKED", "PENDING");
        assertControls(unlock.json(), true, true, true, "10000.00", "NONE");

        clock.advance(Duration.ofSeconds(10));
        ApiClient.Response get = client.get("/cards/" + CMS_REF_3);

        assertThat(get.status()).isEqualTo(200);
        assertStatus(get.json(), "UNLOCKED", "APPLIED");
        assertControls(get.json(), true, true, true, "10000.00", "NONE");
        assertThat(mongoTemplate.findById(CMS_REF_3, Card.class).getStatus()).isEqualTo(CardStatus.UNLOCKED);
    }

    @Test
    void changeTakesEffectAtConfiguredDelayAndStaysApplied() throws Exception {
        ApiClient.Response lock = client.post("/cards/" + CMS_REF_1 + "/lock");
        assertThat(lock.status()).isEqualTo(200);
        assertStatus(lock.json(), "LOCKED", "PENDING");

        clock.advance(Duration.ofSeconds(10).minusNanos(1));
        ApiClient.Response beforeBoundary = client.get("/cards/" + CMS_REF_1);
        assertThat(beforeBoundary.status()).isEqualTo(200);
        assertStatus(beforeBoundary.json(), "LOCKED", "PENDING");
        assertThat(mongoTemplate.findById(CMS_REF_1, Card.class).getStatus()).isEqualTo(CardStatus.UNLOCKED);

        clock.advance(Duration.ofNanos(1));
        ApiClient.Response atBoundary = client.get("/cards/" + CMS_REF_1);
        assertThat(atBoundary.status()).isEqualTo(200);
        assertStatus(atBoundary.json(), "LOCKED", "APPLIED");
        assertThat(mongoTemplate.findById(CMS_REF_1, Card.class).getStatus()).isEqualTo(CardStatus.LOCKED);

        ApiClient.Response later = client.get("/cards/" + CMS_REF_1);
        assertThat(later.status()).isEqualTo(200);
        assertStatus(later.json(), "LOCKED", "APPLIED");
    }

    @Test
    void controlsChangeIsReportedPendingThenApplied() throws Exception {
        ApiClient.Response put = client.put("/cards/" + CMS_REF_1 + "/controls", CONTROLS_BODY);

        assertThat(put.status()).isEqualTo(200);
        assertStatus(put.json(), "UNLOCKED", "NONE");
        assertControls(put.json(), false, true, false, "750.25", "PENDING");

        clock.advance(Duration.ofSeconds(10));
        ApiClient.Response get = client.get("/cards/" + CMS_REF_1);

        assertThat(get.status()).isEqualTo(200);
        assertStatus(get.json(), "UNLOCKED", "NONE");
        assertControls(get.json(), false, true, false, "750.25", "APPLIED");

        Card stored = mongoTemplate.findById(CMS_REF_1, Card.class);
        assertThat(stored.isOnline()).isFalse();
        assertThat(stored.isOverseas()).isTrue();
        assertThat(stored.isAtm()).isFalse();
        assertThat(stored.getPerTransactionLimit()).isEqualByComparingTo("750.25");
        assertThat(stored.getStatus()).isEqualTo(CardStatus.UNLOCKED);
    }

    @Test
    void secondChangeWhilePendingIsRejectedWith409() throws Exception {
        ApiClient.Response lock = client.post("/cards/" + CMS_REF_1 + "/lock");
        assertThat(lock.status()).isEqualTo(200);

        clock.advance(Duration.ofSeconds(3));
        ApiClient.Response conflict = client.put("/cards/" + CMS_REF_1 + "/controls", CONTROLS_BODY);

        assertThat(conflict.status()).isEqualTo(409);
        assertThat(conflict.json().get("error").stringValue()).isNotBlank();

        ApiClient.Response get = client.get("/cards/" + CMS_REF_1);
        assertThat(get.status()).isEqualTo(200);
        assertStatus(get.json(), "LOCKED", "PENDING");
        assertControls(get.json(), true, false, true, "5000.00", "NONE");

        clock.advance(Duration.ofSeconds(7));
        ApiClient.Response applied = client.get("/cards/" + CMS_REF_1);
        assertThat(applied.status()).isEqualTo(200);
        assertStatus(applied.json(), "LOCKED", "APPLIED");
        assertControls(applied.json(), true, false, true, "5000.00", "NONE");
    }

    @Test
    void appliedChangeIsReplacedByNextAcceptedChange() throws Exception {
        ApiClient.Response lock = client.post("/cards/" + CMS_REF_1 + "/lock");
        assertThat(lock.status()).isEqualTo(200);

        clock.advance(Duration.ofSeconds(10));
        ApiClient.Response applied = client.get("/cards/" + CMS_REF_1);
        assertThat(applied.status()).isEqualTo(200);
        assertStatus(applied.json(), "LOCKED", "APPLIED");

        ApiClient.Response replaced = client.put("/cards/" + CMS_REF_1 + "/controls", CONTROLS_BODY);
        assertThat(replaced.status()).isEqualTo(200);
        assertStatus(replaced.json(), "LOCKED", "NONE");
        assertControls(replaced.json(), false, true, false, "750.25", "PENDING");

        clock.advance(Duration.ofSeconds(10));
        ApiClient.Response after = client.get("/cards/" + CMS_REF_1);
        assertThat(after.status()).isEqualTo(200);
        assertStatus(after.json(), "LOCKED", "NONE");
        assertControls(after.json(), false, true, false, "750.25", "APPLIED");

        assertThat(mongoTemplate.findAll(CardChange.class)).hasSize(1);
    }

    @Test
    void timedOutLockCallChangesNothing() throws Exception {
        for (int call = 1; call <= 9; call++) {
            assertThat(client.get("/cards/" + CMS_REF_1).status()).isEqualTo(200);
        }

        assertThatThrownBy(() -> client.send("POST", "/cards/" + CMS_REF_1 + "/lock", null,
                Duration.ofMillis(500)))
                .isInstanceOf(HttpTimeoutException.class);

        ApiClient.Response after = client.get("/cards/" + CMS_REF_1);
        assertThat(after.status()).isEqualTo(200);
        assertStatus(after.json(), "UNLOCKED", "NONE");
        assertControls(after.json(), true, false, true, "5000.00", "NONE");
        assertThat(mongoTemplate.findAll(CardChange.class)).isEmpty();
        assertThat(mongoTemplate.findById(CMS_REF_1, Card.class).getStatus()).isEqualTo(CardStatus.UNLOCKED);
    }

    private static void assertStatus(JsonNode json, String expectedValue, String expectedState) {
        JsonNode status = json.get("status");
        assertThat(status).isNotNull();
        assertThat(status.get("value").stringValue()).isEqualTo(expectedValue);
        assertThat(status.get("state").stringValue()).isEqualTo(expectedState);
    }

    private static void assertControls(JsonNode json, boolean online, boolean overseas, boolean atm,
                                       String limit, String expectedState) {
        JsonNode controls = json.get("controls");
        assertThat(controls).isNotNull();
        assertBooleanField(controls.get("online"), online, expectedState);
        assertBooleanField(controls.get("overseas"), overseas, expectedState);
        assertBooleanField(controls.get("atm"), atm, expectedState);
        JsonNode limitField = controls.get("perTransactionLimit");
        assertThat(limitField.get("state").stringValue()).isEqualTo(expectedState);
        assertThat(limitField.get("value").decimalValue()).isEqualByComparingTo(limit);
    }

    private static void assertBooleanField(JsonNode field, boolean expectedValue, String expectedState) {
        assertThat(field.get("value").isBoolean()).isTrue();
        assertThat(field.get("value").booleanValue()).isEqualTo(expectedValue);
        assertThat(field.get("state").stringValue()).isEqualTo(expectedState);
    }
}
