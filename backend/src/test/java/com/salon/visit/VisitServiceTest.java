package com.salon.visit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.salon.client.Client;
import com.salon.client.ClientRepository;
import com.salon.common.NotFoundException;
import com.salon.media.PhotoService;
import com.salon.staff.StaffService;
import com.salon.tenant.CurrentTenant;
import com.salon.tenant.StaffRole;
import com.salon.tenant.TenantContext;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VisitServiceTest {

    private final VisitRepository visits = mock(VisitRepository.class);
    private final ClientRepository clients = mock(ClientRepository.class);
    private final StaffService staff = mock(StaffService.class);
    private final PhotoService photos = mock(PhotoService.class);
    private final CurrentTenant currentTenant = mock(CurrentTenant.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-17T10:00:00Z"), ZoneOffset.UTC);
    private final VisitService service = new VisitService(visits, clients, staff, photos, currentTenant, clock);

    private final UUID clientId = UUID.randomUUID();
    private final UUID stylistId = UUID.randomUUID();
    private final Client client = mock(Client.class);

    @BeforeEach
    void setUp() {
        when(currentTenant.require()).thenReturn(new TenantContext(UUID.randomUUID(), UUID.randomUUID(), StaffRole.STYLIST));
        when(clients.findActive(clientId)).thenReturn(Optional.of(client));
        when(visits.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(staff.displayNames(anyCollection())).thenReturn(Map.of(stylistId, "Jess"));
        when(photos.forVisits(anyBoolean(), anyCollection())).thenReturn(Map.of());
    }

    private VisitRequest request(UUID stylist) {
        return new VisitRequest(Instant.parse("2026-12-02T11:00:00Z"), " Balayage refresh ", stylist,
            List.of(ServiceType.HIGHLIGHTS, ServiceType.CUT, ServiceType.CUT), "Toner 9.1", null, " ", 5);
    }

    @Test
    void createSavesVisitWithStylistName() {
        when(staff.isMember(stylistId)).thenReturn(true);

        VisitResponse created = service.create(clientId, request(stylistId));

        assertThat(created.styleName()).isEqualTo("Balayage refresh");
        assertThat(created.services()).containsExactly(ServiceType.HIGHLIGHTS, ServiceType.CUT);
        assertThat(created.notes()).isNull();
        assertThat(created.stylistName()).isEqualTo("Jess");
        assertThat(created.clientRating()).isEqualTo(5);
    }

    @Test
    void stylistFromAnotherSalonIsNotFound() {
        when(staff.isMember(stylistId)).thenReturn(false);

        assertThatThrownBy(() -> service.create(clientId, request(stylistId))).isInstanceOf(NotFoundException.class)
            .hasMessage("Stylist not found");
        verify(visits, never()).save(any());
    }

    @Test
    void photosAreOnlyRequestedWithConsent() {
        when(client.hasPhotoConsent()).thenReturn(false);

        service.create(clientId, request(null));

        verify(photos).forVisits(eq(false), anyCollection());
    }

    @Test
    void unknownClientIsNotFound() {
        UUID other = UUID.randomUUID();
        when(clients.findActive(other)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.list(other, null, 20)).isInstanceOf(NotFoundException.class);
    }
}
