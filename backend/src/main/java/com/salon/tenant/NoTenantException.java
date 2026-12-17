package com.salon.tenant;

/** The caller is authenticated but is not an active member of any salon. Mapped to 403. */
public class NoTenantException extends RuntimeException {

    public NoTenantException() {
        super("You are not an active member of a salon");
    }
}
