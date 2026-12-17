package com.salon.media;

import com.salon.client.Client;
import com.salon.client.ClientRepository;
import com.salon.common.AfterCommit;
import com.salon.common.BadRequestException;
import com.salon.common.ConflictException;
import com.salon.common.NotFoundException;
import com.salon.common.UuidV7;
import com.salon.tenant.CurrentTenant;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Client photos. A photo is only stored, shown or used for AI while the client has photo consent;
 * withdrawing consent or erasing the client deletes the photos, their files, and AI previews made
 * from them. Files are written before the row and deleted only after the deleting transaction commits.
 */
@Service
public class PhotoService {

    static final long MAX_BYTES = 20L * 1024 * 1024;
    private static final int LIST_LIMIT = 100;

    private final PhotoRepository photos;
    private final ClientRepository clients;
    private final ObjectStorage storage;
    private final CurrentTenant currentTenant;
    private final Clock clock;

    public PhotoService(PhotoRepository photos, ClientRepository clients, ObjectStorage storage,
            CurrentTenant currentTenant, Clock clock) {
        this.photos = photos;
        this.clients = clients;
        this.storage = storage;
        this.currentTenant = currentTenant;
        this.clock = clock;
    }

    @Transactional
    public PhotoResponse upload(UUID clientId, PhotoKind kind, UUID visitId, byte[] bytes) {
        UUID salonId = currentTenant.require().salonId();
        requireConsentingClient(clientId);
        if (bytes.length == 0 || bytes.length > MAX_BYTES) {
            throw new BadRequestException("Photos must be between 1 byte and 20 MB");
        }
        ImageFormat format = ImageFormat.sniff(bytes)
            .orElseThrow(() -> new BadRequestException("Upload a JPEG, PNG, WebP or HEIC photo"));
        UUID id = UuidV7.next(clock);
        String key = "salons/%s/clients/%s/photos/%s".formatted(salonId, clientId, id);
        storage.put(key, bytes, format.contentType);
        // A visit id of another client or salon fails the composite foreign key: reported as 409.
        Photo saved = photos.save(new Photo(id, clientId, visitId, kind, key, format.contentType, bytes.length,
            Instant.now(clock)));
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<PhotoResponse> listForClient(UUID clientId) {
        Client client = clients.findActive(clientId).orElseThrow(PhotoService::clientNotFound);
        if (!client.hasPhotoConsent()) {
            return List.of();
        }
        return photos.findByClientIdOrderByTakenAtDescIdDesc(clientId, Limit.of(LIST_LIMIT)).stream()
            .map(this::toResponse).toList();
    }

    /** Photos per visit, for clients with consent only; others get an empty map. */
    @Transactional(readOnly = true)
    public Map<UUID, List<PhotoResponse>> forVisits(boolean clientHasConsent, Collection<UUID> visitIds) {
        if (!clientHasConsent || visitIds.isEmpty()) {
            return Map.of();
        }
        return photos.findByVisitIdInOrderByTakenAtAsc(visitIds).stream()
            .collect(Collectors.groupingBy(Photo::getVisitId, Collectors.mapping(this::toResponse, Collectors.toList())));
    }

    @Transactional
    public void delete(UUID photoId) {
        UUID salonId = currentTenant.require().salonId();
        Photo photo = photos.findById(photoId).orElseThrow(() -> new NotFoundException("Photo not found"));
        List<String> keys = new ArrayList<>(photos.generatedImageKeysForPhoto(salonId, photoId));
        keys.add(photo.getStorageKey());
        photos.delete(photo);
        AfterCommit.run(() -> storage.delete(keys));
    }

    /** Erasure / consent withdrawal: removes every photo of the client and every AI preview made from them. */
    @Transactional
    public void deleteAllForClient(UUID clientId) {
        UUID salonId = currentTenant.require().salonId();
        List<String> keys = new ArrayList<>(photos.generatedImageKeysForClient(salonId, clientId));
        List<Photo> all = photos.findByClientId(clientId);
        all.forEach(p -> keys.add(p.getStorageKey()));
        photos.deleteAllInBatch(all);
        AfterCommit.run(() -> storage.delete(keys));
    }

    /** The photo's bytes for an AI request; checks the client still has consent. */
    @Transactional(readOnly = true)
    public PhotoContent contentForAi(UUID photoId) {
        Photo photo = photos.findById(photoId).orElseThrow(() -> new NotFoundException("Photo not found"));
        requireConsentingClient(photo.getClientId());
        return new PhotoContent(photo.getId(), photo.getClientId(), photo.getContentType(),
            storage.get(photo.getStorageKey()));
    }

    /** Checks a photo belongs to the client and returns its content type, without loading the bytes. */
    @Transactional(readOnly = true)
    public String contentTypeOf(UUID clientId, UUID photoId) {
        Photo photo = photos.findById(photoId)
            .filter(p -> p.getClientId().equals(clientId))
            .orElseThrow(() -> new NotFoundException("Photo not found"));
        return photo.getContentType();
    }

    @Transactional(readOnly = true)
    public String urlFor(UUID photoId) {
        return photos.findById(photoId).map(p -> storage.presignedGetUrl(p.getStorageKey())).orElse(null);
    }

    private void requireConsentingClient(UUID clientId) {
        Client client = clients.findActive(clientId).orElseThrow(PhotoService::clientNotFound);
        if (!client.hasPhotoConsent()) {
            throw new ConflictException("This client hasn't given photo consent");
        }
    }

    private static NotFoundException clientNotFound() {
        return new NotFoundException("Client not found");
    }

    private PhotoResponse toResponse(Photo p) {
        return new PhotoResponse(p.getId(), p.getVisitId(), p.getKind(), p.getContentType(),
            storage.presignedGetUrl(p.getStorageKey()), p.getTakenAt());
    }

    public record PhotoContent(UUID photoId, UUID clientId, String contentType, byte[] bytes) {
    }
}
