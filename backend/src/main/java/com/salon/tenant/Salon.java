package com.salon.tenant;

import com.salon.common.AssignedIdEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.UUID;

/** The tenant root. Not tenant-filtered itself, so always look it up by the current tenant's salon id. */
@Entity
@Table(name = "salon")
public class Salon extends AssignedIdEntity {

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SalonPlan plan;

    protected Salon() {
    }

    public Salon(UUID id, String name) {
        super(id);
        this.name = name;
        this.plan = SalonPlan.TRIAL;
    }

    public String getName() {
        return name;
    }

    public SalonPlan getPlan() {
        return plan;
    }
}
