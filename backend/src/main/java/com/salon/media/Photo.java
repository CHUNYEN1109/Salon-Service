package com.salon.media;

import com.salon.common.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

@Entity
@Table(name = "photo")
public class Photo extends AssignedIdEntity {

    @TenantId
    @Column(name = "salon_id", nullable = false, updatable = false)
    private UUID salonId;

    @Column(name = "client_id", nullable = false, updatable = false)
    private UUID clientId;

    @Column(name = "visit_id")
    private UUID visitId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PhotoKind kind;

    @Column(name = "storage_key", nullable = false, updatable = false)
    private String storageKey;

    @Column(name = "content_type", nullable = false, updatable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false, updatable = false)
    private long sizeBytes;

    @Column(name = "taken_at", nullable = false)
    private Instant takenAt;

    protected Photo() {
    }

    Photo(UUID id, UUID clientId, UUID visitId, PhotoKind kind, String storageKey, String contentType,
            long sizeBytes, Instant takenAt) {
        super(id);
        this.clientId = clientId;
        this.visitId = visitId;
        this.kind = kind;
        this.storageKey = storageKey;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.takenAt = takenAt;
    }

    public UUID getClientId() {
        return clientId;
    }

    public UUID getVisitId() {
        return visitId;
    }

    public PhotoKind getKind() {
        return kind;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public String getContentType() {
        return contentType;
    }

    public Instant getTakenAt() {
        return takenAt;
    }
}
