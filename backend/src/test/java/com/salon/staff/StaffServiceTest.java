package com.salon.staff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.salon.common.NotFoundException;
import com.salon.tenant.CurrentTenant;
import com.salon.tenant.NoTenantException;
import com.salon.tenant.SalonPlan;
import com.salon.tenant.SalonService;
import com.salon.tenant.SalonSummary;
import com.salon.tenant.StaffRole;
import com.salon.tenant.TenantContext;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StaffServiceTest {

    @Mock
    StaffRepository staffRepository;

    @Mock
    SalonService salons;

    @Mock
    CurrentTenant currentTenant;

    @InjectMocks
    StaffService service;

    private final UUID salonId = UUID.randomUUID();
    private final UUID staffId = UUID.randomUUID();
    private final SalonSummary salon = new SalonSummary(salonId, "Cut Above", SalonPlan.TRIAL);

    private Staff stylist(UUID id) {
        return new Staff(id, "sub-" + id, "sam@example.com", "Sam", StaffRole.STYLIST);
    }

    @Test
    void meReturnsTheCurrentStaffMemberWithTheirSalon() {
        when(currentTenant.require()).thenReturn(new TenantContext(salonId, staffId, StaffRole.STYLIST));
        when(staffRepository.findById(staffId)).thenReturn(Optional.of(stylist(staffId)));
        when(salons.currentSalon()).thenReturn(salon);

        MeResponse me = service.me();

        assertThat(me).isEqualTo(new MeResponse(staffId, "sam@example.com", "Sam", StaffRole.STYLIST, salon));
    }

    @Test
    void meFailsWhenCallerHasNoTenant() {
        when(currentTenant.require()).thenThrow(new NoTenantException());

        assertThatThrownBy(service::me).isInstanceOf(NoTenantException.class);
        verifyNoInteractions(staffRepository);
    }

    @Test
    void getReturnsNotFoundForIdsOutsideTheSalon() {
        UUID otherSalonsStaff = UUID.randomUUID();
        when(currentTenant.require()).thenReturn(new TenantContext(salonId, staffId, StaffRole.OWNER));
        when(staffRepository.findById(otherSalonsStaff)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(otherSalonsStaff)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void getReturnsTheStaffMember() {
        UUID colleague = UUID.randomUUID();
        when(currentTenant.require()).thenReturn(new TenantContext(salonId, staffId, StaffRole.OWNER));
        when(staffRepository.findById(colleague)).thenReturn(Optional.of(stylist(colleague)));

        assertThat(service.get(colleague).id()).isEqualTo(colleague);
    }

    @Test
    void createOwnerSavesAnActiveOwnerWithTheGivenId() {
        when(staffRepository.save(any(Staff.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(salons.currentSalon()).thenReturn(salon);

        MeResponse me = service.createOwner(staffId, new NewOwner("sub-1", "olive@example.com", "Olive"));

        assertThat(me).isEqualTo(new MeResponse(staffId, "olive@example.com", "Olive", StaffRole.OWNER, salon));
    }
}
