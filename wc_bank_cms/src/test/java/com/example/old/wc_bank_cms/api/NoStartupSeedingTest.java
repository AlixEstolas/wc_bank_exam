package com.example.old.wc_bank_cms.api;

import com.example.old.wc_bank_cms.WcBankCmsApplication;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class NoStartupSeedingTest {

    private static final String TEST_DB = "wc_bank_cms_test";
    private static final String MONGO_URI = "mongodb://localhost:27017";

    @Test
    void startupDoesNotSeedCardsAndUnknownReferenceIs404() throws Exception {
        wipeTestDatabase();

        ConfigurableApplicationContext context = new SpringApplicationBuilder(WcBankCmsApplication.class)
                .run("--server.port=0",
                        "--spring.mongodb.database=" + TEST_DB,
                        "--cms.latency.min=10ms",
                        "--cms.latency.max=20ms",
                        "--server.shutdown=immediate");
        try (MongoClient mongoClient = MongoClients.create(MONGO_URI)) {
            MongoDatabase db = mongoClient.getDatabase(TEST_DB);

            assertThat(db.getCollection("cards").countDocuments()).isZero();
            assertThat(db.getCollection("card_changes").countDocuments()).isZero();

            int port = ((WebServerApplicationContext) context).getWebServer().getPort();
            HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
            HttpResponse<String> response = http.send(
                    HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/cards/CMS-0001"))
                            .timeout(Duration.ofSeconds(10))
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofString());

            assertThat(response.statusCode()).isEqualTo(404);
            assertThat(db.getCollection("cards").countDocuments()).isZero();
            assertThat(db.getCollection("card_changes").countDocuments()).isZero();
        } finally {
            context.close();
        }
    }

    private static void wipeTestDatabase() {
        try (MongoClient mongoClient = MongoClients.create(MONGO_URI)) {
            MongoDatabase db = mongoClient.getDatabase(TEST_DB);
            db.getCollection("cards").drop();
            db.getCollection("card_changes").drop();
        }
    }
}
