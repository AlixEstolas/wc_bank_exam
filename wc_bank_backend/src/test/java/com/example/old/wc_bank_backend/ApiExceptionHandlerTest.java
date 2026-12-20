package com.example.old.wc_bank_backend;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.web.client.ResourceAccessException;

import java.net.ConnectException;
import java.net.SocketTimeoutException;

import static org.assertj.core.api.Assertions.assertThat;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void cmsTimeoutMapsTo408RequestTimeout() {
        ResourceAccessException ex = new ResourceAccessException("I/O error",
                new SocketTimeoutException("Read timed out"));

        ResponseEntity<String> response = handler.handleTimeout(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.REQUEST_TIMEOUT);
        assertThat(response.getBody()).isEqualTo("Request Timeout");
    }

    @Test
    void cmsConnectionFailureMapsTo500() {
        ResourceAccessException ex = new ResourceAccessException("I/O error",
                new ConnectException("Connection refused"));

        ResponseEntity<String> response = handler.handleTimeout(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void unreadableBodyMapsTo400() {
        HttpMessageNotReadableException ex =
                new HttpMessageNotReadableException("bad", new MockHttpInputMessage(new byte[0]));

        ResponseEntity<String> response = handler.handleUnreadableBody(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo("Invalid request body");
    }

    @Test
    void invalidArgumentMapsTo400WithMessage() {
        ResponseEntity<String> response = handler.handleInvalidArgument(
                new IllegalArgumentException("perTransactionLimit must be between 100 and 1000000"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo("perTransactionLimit must be between 100 and 1000000");
    }
}
