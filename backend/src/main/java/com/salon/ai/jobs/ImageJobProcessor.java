package com.salon.ai.jobs;

import com.salon.ai.AiImage;
import com.salon.ai.AiProperties;
import com.salon.ai.imagegen.GeneratedImage;
import com.salon.ai.imagegen.GeneratedImageRepository;
import com.salon.ai.imagegen.ImageGenerationException;
import com.salon.ai.imagegen.ImageGenerationProvider;
import com.salon.ai.recommendation.Recommendation;
import com.salon.ai.recommendation.RecommendationRepository;
import com.salon.ai.recommendation.RecommendedStyle;
import com.salon.ai.recommendation.RecommendedStyleRepository;
import com.salon.ai.recommendation.StyleAdvisorException;
import com.salon.media.ObjectStorage;
import com.salon.media.PhotoService;
import com.salon.tenant.TenantContext;
import com.salon.tenant.TenantScope;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Runs one claimed preview job inside its salon's tenant scope. The slow provider call happens
 * outside any transaction, so no connection is held idle while the image is made.
 */
@Component
class ImageJobProcessor {

    private static final Logger log = LoggerFactory.getLogger(ImageJobProcessor.class);

    private final GeneratedImageRepository images;
    private final RecommendedStyleRepository styles;
    private final RecommendationRepository recommendations;
    private final PhotoService photos;
    private final ImageGenerationProvider provider;
    private final ObjectStorage storage;
    private final TransactionTemplate tx;
    private final AiProperties props;
    private final Clock clock;

    ImageJobProcessor(GeneratedImageRepository images, RecommendedStyleRepository styles,
            RecommendationRepository recommendations, PhotoService photos, ImageGenerationProvider provider,
            ObjectStorage storage, TransactionTemplate tx, AiProperties props, Clock clock) {
        this.images = images;
        this.styles = styles;
        this.recommendations = recommendations;
        this.photos = photos;
        this.provider = provider;
        this.storage = storage;
        this.tx = tx;
        this.props = props;
        this.clock = clock;
    }

    void process(ImageJobQueue.ClaimedJob job) {
        TenantScope.callAs(TenantContext.forBackgroundWork(job.salonId()), () -> {
            run(job);
            return null;
        });
    }

    private void run(ImageJobQueue.ClaimedJob job) {
        try {
            Inputs in = tx.execute(status -> load(job.jobId()));
            if (in == null) {
                return; // deleted meanwhile (photo or client erased)
            }
            var content = photos.contentForAi(in.photoId());
            AiImage.Prepared photo = AiImage.prepare(content.bytes(), content.contentType());
            var picture = provider.generate(photo.bytes(), photo.contentType(), in.styleName(), in.prompt());
            String key = "salons/%s/generated/%s.%s".formatted(job.salonId(), job.jobId(),
                extension(picture.contentType()));
            storage.put(key, picture.bytes(), picture.contentType());
            tx.executeWithoutResult(status ->
                images.findById(job.jobId()).ifPresent(img -> img.succeed(key, clock.instant())));
        } catch (ImageGenerationException e) {
            log.warn("Preview image job {} failed: {}", job.jobId(), e.getMessage());
            if (e.isRetryable()) {
                retryLater(job, e.getMessage());
            } else {
                failForGood(job, e.getMessage());
            }
        } catch (StyleAdvisorException e) {
            failForGood(job, e.getMessage()); // the photo itself can't be used
        } catch (RuntimeException e) {
            log.warn("Preview image job {} failed", job.jobId(), e);
            retryLater(job, "The preview couldn't be made. Try again.");
        }
    }

    private void retryLater(ImageJobQueue.ClaimedJob job, String message) {
        tx.executeWithoutResult(status -> images.findById(job.jobId()).ifPresent(img ->
            img.attemptFailed(message, props.imageJobs().maxAttempts(), clock.instant())));
    }

    private void failForGood(ImageJobQueue.ClaimedJob job, String message) {
        tx.executeWithoutResult(status -> images.findById(job.jobId()).ifPresent(img ->
            img.fail(message, clock.instant())));
    }

    private static String extension(String contentType) {
        return switch (contentType) {
            case "image/jpeg" -> "jpg";
            case "image/webp" -> "webp";
            default -> "png";
        };
    }

    private Inputs load(UUID jobId) {
        GeneratedImage image = images.findById(jobId).orElse(null);
        if (image == null) {
            return null;
        }
        RecommendedStyle style = styles.findById(image.getRecommendedStyleId()).orElse(null);
        if (style == null) {
            return null;
        }
        Recommendation rec = recommendations.findById(style.getRecommendationId()).orElse(null);
        return rec == null ? null : new Inputs(rec.getSourcePhotoId(), style.getName(), style.getImagePrompt());
    }

    private record Inputs(UUID photoId, String styleName, String prompt) {
    }
}
