package com.salon.visit;

import com.salon.client.ClientRepository;
import com.salon.common.Cursor;
import com.salon.common.NotFoundException;
import com.salon.common.PageResponse;
import com.salon.common.UuidV7;
import com.salon.media.PhotoResponse;
import com.salon.media.PhotoService;
import com.salon.staff.StaffService;
import com.salon.tenant.CurrentTenant;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VisitService {

    static final int MAX_PAGE_SIZE = 50;

    private final VisitRepository visits;
    private final ClientRepository clients;
    private final StaffService staff;
    private final PhotoService photos;
    private final CurrentTenant currentTenant;
    private final Clock clock;

    public VisitService(VisitRepository visits, ClientRepository clients, StaffService staff, PhotoService photos,
            CurrentTenant currentTenant, Clock clock) {
        this.visits = visits;
        this.clients = clients;
        this.staff = staff;
        this.photos = photos;
        this.currentTenant = currentTenant;
        this.clock = clock;
    }

    /** The client's visits, newest first, with photos when the client has photo consent. */
    @Transactional(readOnly = true)
    public PageResponse<VisitResponse> list(UUID clientId, String cursor, int pageSize) {
        currentTenant.require();
        boolean consent = clients.findActive(clientId).orElseThrow(VisitService::clientNotFound).hasPhotoConsent();
        int size = Math.clamp(pageSize, 1, MAX_PAGE_SIZE);
        Cursor before = Cursor.decode(cursor);
        Instant beforeAt = before == null ? null : parseInstant(before.sortKey());
        List<Visit> rows = visits.findPage(clientId, beforeAt, before == null ? null : before.id(), Limit.of(size + 1));
        List<Visit> page = rows.size() > size ? rows.subList(0, size) : rows;
        String next = rows.size() > size
            ? new Cursor(page.getLast().getVisitedAt().toString(), page.getLast().getId()).encode() : null;
        return new PageResponse<>(toResponses(page, consent), next);
    }

    @Transactional
    public VisitResponse create(UUID clientId, VisitRequest request) {
        currentTenant.require();
        boolean consent = clients.findActive(clientId).orElseThrow(VisitService::clientNotFound).hasPhotoConsent();
        requireStylist(request.stylistId());
        Visit visit = new Visit(UuidV7.next(clock), clientId);
        visit.update(request);
        return toResponses(List.of(visits.save(visit)), consent).getFirst();
    }

    @Transactional
    public VisitResponse update(UUID visitId, VisitRequest request) {
        currentTenant.require();
        Visit visit = find(visitId);
        requireStylist(request.stylistId());
        visit.update(request);
        boolean consent = clients.findActive(visit.getClientId()).map(c -> c.hasPhotoConsent()).orElse(false);
        return toResponses(List.of(visit), consent).getFirst();
    }

    /** Deletes the visit. Its photos stay with the client, no longer tied to a visit. */
    @Transactional
    public void delete(UUID visitId) {
        currentTenant.require();
        visits.delete(find(visitId));
    }

    private Visit find(UUID id) {
        return visits.findById(id).orElseThrow(() -> new NotFoundException("Visit not found"));
    }

    private void requireStylist(UUID stylistId) {
        if (stylistId != null && !staff.isMember(stylistId)) {
            throw new NotFoundException("Stylist not found");
        }
    }

    private List<VisitResponse> toResponses(List<Visit> page, boolean consent) {
        Map<UUID, String> names = staff.displayNames(page.stream().map(Visit::getStylistId).filter(Objects::nonNull).toList());
        Map<UUID, List<PhotoResponse>> photosByVisit = photos.forVisits(consent, page.stream().map(Visit::getId).toList());
        return page.stream()
            .map(v -> VisitResponse.of(v, v.getStylistId() == null ? null : names.get(v.getStylistId()),
                photosByVisit.getOrDefault(v.getId(), List.of())))
            .toList();
    }

    private static Instant parseInstant(String value) {
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            throw new com.salon.common.BadRequestException("Invalid cursor");
        }
    }

    private static NotFoundException clientNotFound() {
        return new NotFoundException("Client not found");
    }
}
