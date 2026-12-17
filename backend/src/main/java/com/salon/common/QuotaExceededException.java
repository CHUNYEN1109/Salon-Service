package com.salon.common;

/** The salon has used up a usage allowance (e.g. AI style ideas this month). Mapped to 429. */
public class QuotaExceededException extends RuntimeException {

    public QuotaExceededException(String message) {
        super(message);
    }
}
