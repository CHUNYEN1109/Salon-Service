package com.salon.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.salon.common.BadRequestException;
import com.salon.common.Cursor;
import com.salon.common.NotFoundException;
import com.salon.media.PhotoService;
import com.salon.tenant.CurrentTenant;
import com.salon.tenant.StaffRole;
import com.salon.tenant.TenantContext;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;

class ClientServiceTest {

    private final ClientRepository clients = mock(ClientRepository.class);
    private final PhotoService photos = mock(PhotoService.class);
    private final CurrentTenant currentTenant = mock(CurrentTenant.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-17T10:00:00Z"), ZoneOffset.UTC);
    private final ClientService service = new ClientService(clients, photos, currentTenant, clock);

    @BeforeEach
    void tenant() {
        when(currentTenant.require()).thenReturn(new TenantContext(UUID.randomUUID(), UUID.randomUUID(), StaffRole.STYLIST));
        when(clients.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private static ClientRequest request(boolean consent) {
        return new ClientRequest("  Priya Nair ", "", null, HairType.WAVY, "Fine, dense", consent);
    }

    @Test
    void createStampsConsentTimeAndTrimsFields() {
        ClientResponse created = service.create(request(true));

        assertThat(created.fullName()).isEqualTo("Priya Nair");
        assertThat(created.email()).isNull();
        assertThat(created.photoConsentAt()).isEqualTo(clock.instant());
    }

    @Test
    void withdrawingConsentDeletesAllPhotos() {
        Client client = new Client(UUID.randomUUID());
        client.update(request(true));
        client.setPhotoConsent(true, clock.instant());
        when(clients.findActive(client.getId())).thenReturn(Optional.of(client));

        ClientResponse updated = service.update(client.getId(), request(false));

        assertThat(updated.photoConsent()).isFalse();
        assertThat(updated.photoConsentAt()).isNull();
        verify(photos).deleteAllForClient(client.getId());
    }

    @Test
    void keepingConsentDoesNotTouchPhotos() {
        Client client = new Client(UUID.randomUUID());
        client.update(request(true));
        client.setPhotoConsent(true, Instant.parse("2026-06-10T11:00:00Z"));
        when(clients.findActive(client.getId())).thenReturn(Optional.of(client));

        ClientResponse updated = service.update(client.getId(), request(true));

        assertThat(updated.photoConsentAt()).isEqualTo(Instant.parse("2026-06-10T11:00:00Z"));
        verify(photos, never()).deleteAllForClient(any());
    }

    @Test
    void deleteErasesPhotosThenClient() {
        Client client = new Client(UUID.randomUUID());
        when(clients.findActive(client.getId())).thenReturn(Optional.of(client));

        service.delete(client.getId());

        verify(photos).deleteAllForClient(client.getId());
        verify(clients).delete(client);
    }

    @Test
    void unknownClientIsNotFound() {
        UUID id = UUID.randomUUID();
        when(clients.findActive(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void listEscapesLikeWildcardsAndReturnsCursorWhenMoreRowsExist() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        when(clients.findPage(eq("%50\\%\\_off%"), eq(null), eq(null), eq(Limit.of(2))))
            .thenReturn(List.of(new ClientSummary(a, "Ava", null), new ClientSummary(b, "Ben", null)));

        var page = service.list(" 50%_OFF ", null, 1);

        assertThat(page.items()).extracting(ClientSummary::id).containsExactly(a);
        assertThat(Cursor.decode(page.nextCursor())).isEqualTo(new Cursor("ava", a));
    }

    @Test
    void malformedCursorIsBadRequest() {
        assertThatThrownBy(() -> service.list(null, "%%%", 10)).isInstanceOf(BadRequestException.class);
    }
}
