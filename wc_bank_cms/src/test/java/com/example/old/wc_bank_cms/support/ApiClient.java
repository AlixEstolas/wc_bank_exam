package com.example.old.wc_bank_cms.support;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class ApiClient {

    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final JsonMapper mapper = JsonMapper.builder()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .build();
    private final String baseUrl;

    public ApiClient(int port) {
        this.baseUrl = "http://localhost:" + port;
    }

    public Response get(String path) throws IOException, InterruptedException {
        return send("GET", path, null, DEFAULT_TIMEOUT);
    }

    public Response post(String path) throws IOException, InterruptedException {
        return send("POST", path, null, DEFAULT_TIMEOUT);
    }

    public Response post(String path, String jsonBody) throws IOException, InterruptedException {
        return send("POST", path, jsonBody, DEFAULT_TIMEOUT);
    }

    public Response put(String path, String jsonBody) throws IOException, InterruptedException {
        return send("PUT", path, jsonBody, DEFAULT_TIMEOUT);
    }

    public Response send(String method, String path, String jsonBody, Duration timeout)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(timeout)
                .header("Accept", "application/json");
        if (jsonBody != null) {
            builder.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(jsonBody));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }
        HttpResponse<String> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        String body = response.body();
        JsonNode json = (body == null || body.isBlank()) ? null : mapper.readTree(body);
        return new Response(response.statusCode(), body, json);
    }

    public record Response(int status, String body, JsonNode json) {
    }
}
