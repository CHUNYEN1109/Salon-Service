package com.salon.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.salon.InMemoryObjectStorage;
import com.salon.TestImages;
import com.salon.client.Client;
import com.salon.client.ClientRepository;
import com.salon.common.BadRequestException;
import com.salon.common.ConflictException;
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

class PhotoServiceTest {

    private final PhotoRepository photos = mock(PhotoRepository.class);
    private final ClientRepository clients = mock(ClientRepository.class);
    private final InMemoryObjectStorage storage = new InMemoryObjectStorage();
    private final CurrentTenant currentTenant = mock(CurrentTenant.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-17T10:00:00Z"), ZoneOffset.UTC);
    private final PhotoService service = new PhotoService(photos, clients, storage, currentTenant, clock);

    private final UUID salonId = UUID.randomUUID();
    private final UUID clientId = UUID.randomUUID();
    private final Client client = mock(Client.class);

    @BeforeEach
    void setUp() {
        when(currentTenant.require()).thenReturn(new TenantContext(salonId, UUID.randomUUID(), StaffRole.STYLIST));
        when(clients.findActive(clientId)).thenReturn(Optional.of(client));
        when(photos.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void uploadStoresFileUnderTheSalonPrefixWithDetectedType() {
        when(client.hasPhotoConsent()).thenReturn(true);

        PhotoResponse photo = service.upload(clientId, PhotoKind.BEFORE, null, TestImages.png());

        assertThat(photo.contentType()).isEqualTo("image/png");
        assertThat(storage.objects).hasSize(1);
        assertThat(storage.objects.keySet().iterator().next()).startsWith("salons/" + salonId + "/clients/" + clientId + "/");
        assertThat(photo.url()).startsWith("https://storage.test/");
    }

    @Test
    void uploadWithoutConsentIsRefusedAndStoresNothing() {
        when(client.hasPhotoConsent()).thenReturn(false);

        assertThatThrownBy(() -> service.upload(clientId, PhotoKind.BEFORE, null, TestImages.png()))
            .isInstanceOf(ConflictException.class);
        assertThat(storage.objects).isEmpty();
        verify(photos, never()).save(any());
    }

    @Test
    void uploadRejectsFilesThatAreNotImages() {
        when(client.hasPhotoConsent()).thenReturn(true);

        assertThatThrownBy(() -> service.upload(clientId, PhotoKind.BEFORE, null, "<script>".getBytes()))
            .isInstanceOf(BadRequestException.class);
        assertThat(storage.objects).isEmpty();
    }

    @Test
    void listIsEmptyWithoutConsent() {
        when(client.hasPhotoConsent()).thenReturn(false);

        assertThat(service.listForClient(clientId)).isEmpty();
    }

    @Test
    void deleteAllForClientRemovesRowsPhotoFilesAndPreviewFiles() {
        storage.put("photo-key", new byte[] {1}, "image/png");
        storage.put("preview-key", new byte[] {1}, "image/png");
        storage.put("someone-else", new byte[] {1}, "image/png");
        Photo photo = new Photo(UUID.randomUUID(), clientId, null, PhotoKind.AFTER, "photo-key", "image/png", 1, clock.instant());
        when(photos.findByClientId(clientId)).thenReturn(List.of(photo));
        when(photos.generatedImageKeysForClient(salonId, clientId)).thenReturn(List.of("preview-key"));

        service.deleteAllForClient(clientId);

        verify(photos).deleteAllInBatch(List.of(photo));
        assertThat(storage.objects).containsOnlyKeys("someone-else");
    }
}
