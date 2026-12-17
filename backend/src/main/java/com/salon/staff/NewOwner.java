package com.salon.staff;

/** Identity details of the person creating a salon, taken from their access token. */
public record NewOwner(String identitySubject, String email, String displayName) {
}
