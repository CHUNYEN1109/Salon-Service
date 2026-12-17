package com.salon.visit;

import com.salon.common.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.TenantId;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "visit")
public class Visit extends AssignedIdEntity {

    @TenantId
    @Column(name = "salon_id", nullable = false, updatable = false)
    private UUID salonId;

    @Column(name = "client_id", nullable = false, updatable = false)
    private UUID clientId;

    @Column(name = "stylist_id")
    private UUID stylistId;

    @Column(name = "visited_at", nullable = false)
    private Instant visitedAt;

    @Column(name = "style_name", nullable = false)
    private String styleName;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false, columnDefinition = "text[]")
    private String[] services;

    @Column(name = "colour_formula")
    private String colourFormula;

    @Column(name = "products_used")
    private String productsUsed;

    private String notes;

    @Column(name = "client_rating")
    private Short clientRating;

    protected Visit() {
    }

    Visit(UUID id, UUID clientId) {
        super(id);
        this.clientId = clientId;
    }

    void update(VisitRequest r) {
        this.stylistId = r.stylistId();
        this.visitedAt = r.visitedAt();
        this.styleName = r.styleName().strip();
        this.services = r.services() == null ? new String[0]
            : r.services().stream().distinct().map(Enum::name).toArray(String[]::new);
        this.colourFormula = blankToNull(r.colourFormula());
        this.productsUsed = blankToNull(r.productsUsed());
        this.notes = blankToNull(r.notes());
        this.clientRating = r.clientRating() == null ? null : r.clientRating().shortValue();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    public UUID getClientId() {
        return clientId;
    }

    public UUID getStylistId() {
        return stylistId;
    }

    public Instant getVisitedAt() {
        return visitedAt;
    }

    public String getStyleName() {
        return styleName;
    }

    public List<ServiceType> getServices() {
        return Arrays.stream(services).map(ServiceType::valueOf).toList();
    }

    public String getColourFormula() {
        return colourFormula;
    }

    public String getProductsUsed() {
        return productsUsed;
    }

    public String getNotes() {
        return notes;
    }

    public Short getClientRating() {
        return clientRating;
    }
}
