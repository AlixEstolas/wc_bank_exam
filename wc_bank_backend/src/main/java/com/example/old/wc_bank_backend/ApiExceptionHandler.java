package com.example.old.wc_bank_backend;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;

import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;

import java.net.SocketTimeoutException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler({SocketTimeoutException.class, ResourceAccessException.class})
    public ResponseEntity<String> handleTimeout(Throwable ex) {
        if (hasCause(ex, SocketTimeoutException.class)) {
            return ResponseEntity
                    .status(HttpStatus.REQUEST_TIMEOUT)
                    .body("Request Timeout");
        }
        return ResponseEntity.internalServerError().build();
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<String> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body("Invalid request body");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleInvalidArgument(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(ex.getMessage());
    }

    private boolean hasCause(Throwable throwable, Class<? extends Throwable> type) {
        Throwable current = throwable;
        while (current != null) {
            if (type.isInstance(current)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

}
