package com.salon.ai.imagegen;

import com.salon.common.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/** A preview-image job and, once it succeeds, its result. The table is also the work queue. */
@Entity
@Table(name = "generated_image")
public class GeneratedImage extends AssignedIdEntity {

    @TenantId
    @Column(name = "salon_id", nullable = false, updatable = false)
    private UUID salonId;

    @Column(name = "recommended_style_id", nullable = false, updatable = false)
    private UUID recommendedStyleId;

    @Column(nullable = false, updatable = false)
    private String provider;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GeneratedImageStatus status;

    @Column(nullable = false)
    private short attempts;

    @Column(name = "storage_key")
    private String storageKey;

    @Column(name = "error_message")
    private String errorMessage;

    @Column(name = "run_after", nullable = false)
    private Instant runAfter;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    protected GeneratedImage() {
    }

    public GeneratedImage(UUID id, UUID recommendedStyleId, String provider, Instant now) {
        super(id);
        this.recommendedStyleId = recommendedStyleId;
        this.provider = provider;
        this.status = GeneratedImageStatus.QUEUED;
        this.runAfter = now;
    }

    public void succeed(String storageKey, Instant now) {
        this.status = GeneratedImageStatus.SUCCEEDED;
        this.storageKey = storageKey;
        this.errorMessage = null;
        this.completedAt = now;
    }

    /** Requeues with back-off, or fails for good after {@code maxAttempts}. */
    public void attemptFailed(String message, int maxAttempts, Instant now) {
        this.errorMessage = message;
        if (attempts >= maxAttempts) {
            this.status = GeneratedImageStatus.FAILED;
            this.completedAt = now;
        } else {
            this.status = GeneratedImageStatus.QUEUED;
            this.runAfter = now.plusSeconds(30L * attempts);
        }
    }

    /** Fails for good: trying again cannot help. */
    public void fail(String message, Instant now) {
        this.status = GeneratedImageStatus.FAILED;
        this.errorMessage = message;
        this.completedAt = now;
    }

    public String getProvider() {
        return provider;
    }

    public UUID getRecommendedStyleId() {
        return recommendedStyleId;
    }

    public GeneratedImageStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
