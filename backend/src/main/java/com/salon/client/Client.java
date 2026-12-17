package com.salon.client;

import com.salon.common.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/** A salon's client. Holds personal data: never send names or contact details to AI providers. */
@Entity
@Table(name = "client")
public class Client extends AssignedIdEntity {

    @TenantId
    @Column(name = "salon_id", nullable = false, updatable = false)
    private UUID salonId;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    private String email;

    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(name = "hair_type")
    private HairType hairType;

    @Column(name = "hair_notes")
    private String hairNotes;

    @Column(name = "photo_consent", nullable = false)
    private boolean photoConsent;

    @Column(name = "photo_consent_at")
    private Instant photoConsentAt;

    @Column(name = "archived_at")
    private Instant archivedAt;

    protected Client() {
    }

    Client(UUID id) {
        super(id);
    }

    void update(ClientRequest request) {
        this.fullName = request.fullName().strip();
        this.email = blankToNull(request.email());
        this.phone = blankToNull(request.phone());
        this.hairType = request.hairType();
        this.hairNotes = blankToNull(request.hairNotes());
    }

    /** Records consent with its time; withdrawing clears both. Returns true if consent was withdrawn. */
    boolean setPhotoConsent(boolean consent, Instant now) {
        boolean withdrawn = this.photoConsent && !consent;
        if (consent && !this.photoConsent) {
            this.photoConsentAt = now;
        } else if (!consent) {
            this.photoConsentAt = null;
        }
        this.photoConsent = consent;
        return withdrawn;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    public UUID getSalonId() {
        return salonId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public HairType getHairType() {
        return hairType;
    }

    public String getHairNotes() {
        return hairNotes;
    }

    public boolean hasPhotoConsent() {
        return photoConsent;
    }

    public Instant getPhotoConsentAt() {
        return photoConsentAt;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }
}
