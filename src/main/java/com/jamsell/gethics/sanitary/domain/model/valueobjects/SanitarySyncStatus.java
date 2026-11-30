package com.jamsell.gethics.sanitary.domain.model.valueobjects;

/** US-40: result of syncing one queued operation (same idea as CareSyncStatus of US-19). */
public enum SanitarySyncStatus {
    CREATED,
    DUPLICATE,
    CONFLICT,
    REJECTED
}
