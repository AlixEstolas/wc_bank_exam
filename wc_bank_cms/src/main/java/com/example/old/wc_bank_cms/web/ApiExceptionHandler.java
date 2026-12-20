package com.example.old.wc_bank_cms.web;

import com.example.old.wc_bank_cms.dto.ApiError;
import com.example.old.wc_bank_cms.service.CardNotFoundException;
import com.example.old.wc_bank_cms.service.ChangePendingException;
import com.example.old.wc_bank_cms.service.InvalidChangeException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(CardNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiError handleCardNotFound(CardNotFoundException ex) {
        return apiError(ex.getMessage());
    }

    @ExceptionHandler(InvalidChangeException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleInvalidChange(InvalidChangeException ex) {
        return apiError(ex.getMessage());
    }

    @ExceptionHandler(ChangePendingException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleChangePending(ChangePendingException ex) {
        return apiError(ex.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleUnreadableBody(HttpMessageNotReadableException ex) {
        return apiError("Malformed or invalid request body");
    }

    private static ApiError apiError(String message) {
        ApiError error = new ApiError();
        error.setError(message);
        return error;
    }
}
