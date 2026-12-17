package com.salon.ai.imagegen;

/** The instruction every image service gets: restyle the hair only, so the photo stays the same person. */
final class PreviewPrompt {

    private PreviewPrompt() {
    }

    static String forStyle(String styleName, String prompt) {
        return """
            Edit this photo to show the same person with a new hairstyle: %s.
            %s
            Change only the hair. Keep the person's face, identity, skin, expression, pose, clothing, \
            background, lighting and framing exactly as they are. The result must look like a real photograph \
            taken in a salon, with no text, labels or borders added.""".formatted(styleName.strip(), prompt.strip());
    }
}
