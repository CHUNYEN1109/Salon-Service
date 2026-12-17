package com.salon.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SalonServiceTest {

    @Mock
    SalonRepository salons;

    @Mock
    CurrentTenant currentTenant;

    @InjectMocks
    SalonService service;

    private final UUID salonId = UUID.randomUUID();

    @Test
    void currentSalonLooksUpTheTenantsSalon() {
        when(currentTenant.require()).thenReturn(new TenantContext(salonId, UUID.randomUUID(), StaffRole.OWNER));
        when(salons.findById(salonId)).thenReturn(Optional.of(new Salon(salonId, "Cut Above")));

        SalonSummary salon = service.currentSalon();

        assertThat(salon).isEqualTo(new SalonSummary(salonId, "Cut Above", SalonPlan.TRIAL));
    }

    @Test
    void currentSalonFailsWhenNoTenantIsBound() {
        when(currentTenant.require()).thenThrow(new NoTenantException());

        assertThatThrownBy(service::currentSalon).isInstanceOf(NoTenantException.class);
    }

    @Test
    void createStartsNewSalonsOnTheTrialPlan() {
        when(salons.save(any(Salon.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SalonSummary salon = service.create(salonId, "Cut Above");

        assertThat(salon.plan()).isEqualTo(SalonPlan.TRIAL);
        assertThat(salon.id()).isEqualTo(salonId);
    }
}
