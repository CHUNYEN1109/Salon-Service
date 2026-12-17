package com.salon.common;

import java.util.List;

/**
 * One page of a keyset-paginated list. Pass {@code nextCursor} back as {@code cursor} for the next
 * page; it is {@code null} on the last page. Cursors are opaque to clients.
 */
public record PageResponse<T>(List<T> items, String nextCursor) {
}
