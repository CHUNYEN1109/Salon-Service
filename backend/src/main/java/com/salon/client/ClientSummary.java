package com.salon.client;

import java.time.Instant;
import java.util.UUID;

/** A row of the client list. */
public record ClientSummary(UUID id, String fullName, Instant lastVisitAt) {
}
