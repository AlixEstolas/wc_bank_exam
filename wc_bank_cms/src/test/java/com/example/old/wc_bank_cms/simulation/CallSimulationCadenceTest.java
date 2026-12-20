package com.example.old.wc_bank_cms.simulation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "cms.latency.min=50ms",
        "cms.latency.max=100ms"
})
class CallSimulationCadenceTest {

    @LocalServerPort
    private int port;

    @Autowired
    private CmsCallSimulator simulator;

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @BeforeEach
    void resetSimulator() {
        simulator.reset();
    }

    @Test
    void everyTenthCallTimesOutAndOthersAreAnswered() throws Exception {
        URI uri = URI.create("http://localhost:" + port + "/cards/CMS-0001");
        // Warm up the JDK HttpClient and server-side dispatch (first call pays class-loading cost), then start counting fresh.
        client.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        simulator.reset();

        for (int call = 1; call <= 20; call++) {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofMillis(500))
                    .GET()
                    .build();
            if (call % 10 == 0) {
                assertThatThrownBy(() -> client.send(request, HttpResponse.BodyHandlers.ofString()))
                        .as("call %d should time out", call)
                        .isInstanceOf(HttpTimeoutException.class);
            } else {
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                assertThat(response.statusCode())
                        .as("call %d should be answered", call)
                        .isBetween(200, 599);
            }
        }
    }
}
