package com.salon.common;

/** The request cannot be processed as sent (beyond Bean Validation). Mapped to 400. */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
