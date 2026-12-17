package com.salon.tenant;

import java.util.UUID;

public record SalonSummary(UUID id, String name, SalonPlan plan) {

    static SalonSummary of(Salon salon) {
        return new SalonSummary(salon.getId(), salon.getName(), salon.getPlan());
    }
}
