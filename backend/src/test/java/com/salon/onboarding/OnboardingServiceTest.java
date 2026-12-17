package com.salon.onboarding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.salon.common.ConflictException;
import com.salon.staff.MeResponse;
import com.salon.staff.NewOwner;
import com.salon.staff.StaffService;
import com.salon.tenant.SalonService;
import com.salon.tenant.StaffRole;
import com.salon.tenant.TenantContext;
import com.salon.tenant.TenantScope;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OnboardingServiceTest {

    @Mock
    SalonService salons;

    @Mock
    StaffService staff;

    @Mock
    TransactionTemplate transaction;

    @InjectMocks
    OnboardingService service;

    private final NewOwner owner = new NewOwner("sub-1", "olive@example.com", "Olive");

    @BeforeEach
    void runTransactionCallbacksInline() {
        when(transaction.execute(any())).thenAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(null);
        });
    }

    @Test
    void rejectsCallerWhoAlreadyBelongsToASalon() {
        when(staff.isMemberOfAnySalon("sub-1")).thenReturn(true);

        assertThatThrownBy(() -> service.createSalon(owner, "Cut Above")).isInstanceOf(ConflictException.class);
        verifyNoInteractions(salons);
    }

    @Test
    void createsSalonAndOwnerInsideTheNewSalonsTenantScope() {
        AtomicReference<TenantContext> scopeDuringSave = new AtomicReference<>();
        when(staff.createOwner(any(), eq(owner))).thenAnswer(invocation -> {
            scopeDuringSave.set(TenantScope.current().orElseThrow());
            return null;
        });

        service.createSalon(owner, "Cut Above");

        TenantContext tenant = scopeDuringSave.get();
        assertThat(tenant.role()).isEqualTo(StaffRole.OWNER);
        verify(salons).create(tenant.salonId(), "Cut Above");
        verify(staff).createOwner(tenant.staffId(), owner);
    }

    @Test
    void trimsTheSalonName() {
        service.createSalon(owner, "  Cut Above  ");

        verify(salons).create(any(UUID.class), eq("Cut Above"));
    }

    @Test
    void returnsTheNewOwnersProfile() {
        MeResponse expected = new MeResponse(UUID.randomUUID(), "olive@example.com", "Olive", StaffRole.OWNER, null);
        when(staff.createOwner(any(), eq(owner))).thenReturn(expected);

        assertThat(service.createSalon(owner, "Cut Above")).isEqualTo(expected);
    }
}
