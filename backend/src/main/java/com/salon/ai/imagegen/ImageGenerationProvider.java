package com.salon.ai.imagegen;

/**
 * Makes a preview of the client wearing a suggested style by editing their photo. Claude does not
 * generate images, so this is a separate, pluggable service. Implementations receive only the photo
 * and a hair-only prompt, never names or contact details.
 */
public interface ImageGenerationProvider {

    /** Stored on each job, e.g. "fake". */
    String name();

    GeneratedPicture generate(byte[] sourcePhoto, String sourceContentType, String styleName, String prompt);

    record GeneratedPicture(byte[] bytes, String contentType) {
    }
}
