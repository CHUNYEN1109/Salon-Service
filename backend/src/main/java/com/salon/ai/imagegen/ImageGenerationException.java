package com.salon.ai.imagegen;

/**
 * A preview could not be made. The message is safe to show to staff. {@code retryable} is false when
 * trying again cannot help (the service declined the photo, or the key is wrong), so the job fails at once.
 */
public class ImageGenerationException extends RuntimeException {

    private final boolean retryable;

    public ImageGenerationException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public ImageGenerationException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
