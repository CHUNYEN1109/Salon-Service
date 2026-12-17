package com.salon.staff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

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
class StaffMembershipResolverTest {

    @Mock
    StaffRepository staffRepository;

    @InjectMocks
    StaffMembershipResolver resolver;

    @Test
    void mapsActiveStaffRowToTenantContext() {
        UUID salonId = UUID.randomUUID();
        UUID staffId = UUID.randomUUID();
        when(staffRepository.findActiveMembership("sub-1")).thenReturn(Optional.of(membership(salonId, staffId)));

        Optional<TenantContext> tenant = resolver.resolve("sub-1");

        assertThat(tenant).contains(new TenantContext(salonId, staffId, StaffRole.RECEPTION));
    }

    @Test
    void unknownOrInactiveStaffHasNoTenant() {
        when(staffRepository.findActiveMembership("sub-unknown")).thenReturn(Optional.empty());

        assertThat(resolver.resolve("sub-unknown")).isEmpty();
    }

    private static StaffMembership membership(UUID salonId, UUID staffId) {
        return new StaffMembership() {
            @Override
            public UUID getStaffId() {
                return staffId;
            }

            @Override
            public UUID getSalonId() {
                return salonId;
            }

            @Override
            public String getRole() {
                return "RECEPTION";
            }
        };
    }
}
