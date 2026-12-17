package com.salon.common;

/** The resource does not exist in the caller's salon. Also used for other salons' ids. Mapped to 404. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
