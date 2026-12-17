package com.salon.tenant;

import java.util.Optional;

/**
 * Binds a {@link TenantContext} to the current thread for the duration of a call.
 *
 * <p>Uses a {@link ScopedValue}: the binding is immutable and ends with the call, so it cannot
 * leak into the next request served by the same thread. Hibernate reads it when a session is
 * opened (see {@link TenantIdentifierResolver}), so bind it <em>before</em> starting a transaction.
 */
public final class TenantScope {

    private static final ScopedValue<TenantContext> CURRENT = ScopedValue.newInstance();

    private TenantScope() {
    }

    public static Optional<TenantContext> current() {
        return CURRENT.isBound() ? Optional.of(CURRENT.get()) : Optional.empty();
    }

    public static <R, X extends Throwable> R callAs(TenantContext tenant, ScopedValue.CallableOp<R, X> op) throws X {
        return ScopedValue.where(CURRENT, tenant).call(op);
    }
}
