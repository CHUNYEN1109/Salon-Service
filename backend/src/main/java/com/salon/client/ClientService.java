package com.salon.client;

import com.salon.common.Cursor;
import com.salon.common.NotFoundException;
import com.salon.common.PageResponse;
import com.salon.common.UuidV7;
import com.salon.media.PhotoService;
import com.salon.tenant.CurrentTenant;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClientService {

    static final int MAX_PAGE_SIZE = 100;

    private final ClientRepository clients;
    private final PhotoService photos;
    private final CurrentTenant currentTenant;
    private final Clock clock;

    public ClientService(ClientRepository clients, PhotoService photos, CurrentTenant currentTenant, Clock clock) {
        this.clients = clients;
        this.photos = photos;
        this.currentTenant = currentTenant;
        this.clock = clock;
    }

    /** Active clients by name; {@code search} matches anywhere in the name, case-insensitively. */
    @Transactional(readOnly = true)
    public PageResponse<ClientSummary> list(String search, String cursor, int pageSize) {
        currentTenant.require();
        int size = Math.clamp(pageSize, 1, MAX_PAGE_SIZE);
        Cursor after = Cursor.decode(cursor);
        String pattern = search == null || search.isBlank() ? null : "%" + escapeLike(search.strip().toLowerCase(Locale.ROOT)) + "%";
        // Fetch one extra row to know whether another page exists.
        List<ClientSummary> rows = clients.findPage(pattern, after == null ? null : after.sortKey(),
            after == null ? null : after.id(), Limit.of(size + 1));
        if (rows.size() <= size) {
            return new PageResponse<>(rows, null);
        }
        List<ClientSummary> page = rows.subList(0, size);
        ClientSummary last = page.getLast();
        return new PageResponse<>(page, new Cursor(last.fullName().toLowerCase(Locale.ROOT), last.id()).encode());
    }

    @Transactional(readOnly = true)
    public ClientResponse get(UUID id) {
        currentTenant.require();
        return ClientResponse.of(find(id));
    }

    @Transactional
    public ClientResponse create(ClientRequest request) {
        currentTenant.require();
        Client client = new Client(UuidV7.next(clock));
        client.update(request);
        client.setPhotoConsent(request.photoConsent(), clock.instant());
        return ClientResponse.of(clients.save(client));
    }

    /** Replaces the client's details. Withdrawing photo consent deletes all of their photos. */
    @Transactional
    public ClientResponse update(UUID id, ClientRequest request) {
        currentTenant.require();
        Client client = find(id);
        client.update(request);
        if (client.setPhotoConsent(request.photoConsent(), clock.instant())) {
            photos.deleteAllForClient(id);
        }
        return ClientResponse.of(client);
    }

    /** Erasure: deletes the client with their visits, photos and AI data (database cascade + stored files). */
    @Transactional
    public void delete(UUID id) {
        currentTenant.require();
        Client client = find(id);
        photos.deleteAllForClient(id);
        clients.delete(client);
    }

    private Client find(UUID id) {
        return clients.findActive(id).orElseThrow(() -> new NotFoundException("Client not found"));
    }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
