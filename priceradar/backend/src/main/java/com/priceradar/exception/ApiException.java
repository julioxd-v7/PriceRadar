package com.priceradar.exception;

import org.springframework.http.HttpStatus;

/** Exceção de negócio que já carrega o status HTTP adequado. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
