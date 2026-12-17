package com.salon.ai.recommendation;

/** The advisor could not produce usable ideas; the message is safe to show to staff. */
public class StyleAdvisorException extends RuntimeException {

    public StyleAdvisorException(String message) {
        super(message);
    }

    public StyleAdvisorException(String message, Throwable cause) {
        super(message, cause);
    }
}
