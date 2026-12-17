package com.salon.ai.imagegen;

import com.salon.common.UuidV7;
import com.salon.media.ObjectStorage;
import java.time.Clock;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Queues preview images and reports the latest preview of each style. */
@Service
public class PreviewImageService {

    private final GeneratedImageRepository images;
    private final ImageGenerationProvider provider;
    private final ObjectStorage storage;
    private final Clock clock;

    public PreviewImageService(GeneratedImageRepository images, ImageGenerationProvider provider,
            ObjectStorage storage, Clock clock) {
        this.images = images;
        this.provider = provider;
        this.storage = storage;
        this.clock = clock;
    }

    /** Queues a new preview for each style; the worker picks them up. Call inside the tenant's transaction. */
    @Transactional
    public void enqueue(Collection<UUID> styleIds) {
        for (UUID styleId : styleIds) {
            images.save(new GeneratedImage(UuidV7.next(clock), styleId, provider.name(), clock.instant()));
        }
    }

    /** The newest preview per style. */
    @Transactional(readOnly = true)
    public Map<UUID, Preview> latestFor(Collection<UUID> styleIds) {
        Map<UUID, Preview> latest = new LinkedHashMap<>();
        if (styleIds.isEmpty()) {
            return latest;
        }
        for (GeneratedImage img : images.findByRecommendedStyleIdInOrderByCreatedAtDescIdDesc(styleIds)) {
            latest.putIfAbsent(img.getRecommendedStyleId(), new Preview(img.getStatus(),
                img.getStorageKey() == null ? null : storage.presignedGetUrl(img.getStorageKey()),
                img.getStatus() == GeneratedImageStatus.FAILED ? img.getErrorMessage() : null,
                "fake".equals(img.getProvider())));
        }
        return latest;
    }

    /**
     * @param url         a short-lived presigned URL, set once the preview has SUCCEEDED
     * @param placeholder made by the offline stand-in, not a real image service
     */
    public record Preview(GeneratedImageStatus status, String url, String errorMessage, boolean placeholder) {
    }
}
