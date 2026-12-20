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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CallSimulationDefaultsTest {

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

    private HttpRequest get(String path, Duration timeout) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(timeout)
                .GET()
                .build();
    }

    @Test
    void answeredCallWithDefaultLatencyTakesBetweenOneAndThreeSeconds() throws Exception {
        long start = System.nanoTime();
        HttpResponse<String> response = client.send(get("/cards/CMS-0001", Duration.ofSeconds(10)),
                HttpResponse.BodyHandlers.ofString());
        long elapsedMs = Duration.ofNanos(System.nanoTime() - start).toMillis();

        assertThat(response.statusCode()).isBetween(200, 599);
        assertThat(elapsedMs).isGreaterThanOrEqualTo(1000L).isLessThanOrEqualTo(3000L);
    }

    @Test
    void tenthCallIsLeftUnansweredUntilClientTimesOut() throws Exception {
        for (int call = 1; call <= 9; call++) {
            HttpResponse<String> response = client.send(get("/cards/CMS-0001", Duration.ofSeconds(10)),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(response.statusCode()).isBetween(200, 599);
        }

        long start = System.nanoTime();
        assertThatThrownBy(() -> client.send(get("/cards/CMS-0001", Duration.ofSeconds(4)),
                HttpResponse.BodyHandlers.ofString()))
                .isInstanceOf(HttpTimeoutException.class);
        long elapsedMs = Duration.ofNanos(System.nanoTime() - start).toMillis();
        assertThat(elapsedMs).isGreaterThanOrEqualTo(3500L);

        HttpResponse<String> eleventh = client.send(get("/cards/CMS-0001", Duration.ofSeconds(10)),
                HttpResponse.BodyHandlers.ofString());
        assertThat(eleventh.statusCode()).isBetween(200, 599);
    }
}
