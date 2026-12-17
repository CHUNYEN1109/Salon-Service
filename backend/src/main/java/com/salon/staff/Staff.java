package com.salon.staff;

import com.salon.common.AssignedIdEntity;
import com.salon.tenant.StaffRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/** A person who logs in to a salon. {@code identitySubject} is the OIDC {@code sub} claim. */
@Entity
@Table(name = "staff")
public class Staff extends AssignedIdEntity {

    /** Set by Hibernate from the current tenant on insert; reads are filtered by it. */
    @TenantId
    @Column(name = "salon_id", nullable = false, updatable = false)
    private UUID salonId;

    @Column(name = "identity_subject", nullable = false, updatable = false)
    private String identitySubject;

    @Column(nullable = false)
    private String email;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StaffRole role;

    @Column(nullable = false)
    private boolean active;

    protected Staff() {
    }

    public Staff(UUID id, String identitySubject, String email, String displayName, StaffRole role) {
        super(id);
        this.identitySubject = identitySubject;
        this.email = email;
        this.displayName = displayName;
        this.role = role;
        this.active = true;
    }

    public UUID getSalonId() {
        return salonId;
    }

    public String getIdentitySubject() {
        return identitySubject;
    }

    public String getEmail() {
        return email;
    }

    public String getDisplayName() {
        return displayName;
    }

    public StaffRole getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }
}
