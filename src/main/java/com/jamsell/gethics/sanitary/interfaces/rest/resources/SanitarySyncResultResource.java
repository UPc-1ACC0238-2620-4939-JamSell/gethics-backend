package com.jamsell.gethics.sanitary.interfaces.rest.resources;

import com.jamsell.gethics.sanitary.domain.model.valueobjects.SanitarySyncStatus;

import java.util.UUID;

public record SanitarySyncResultResource(UUID clientRequestId, SanitarySyncStatus status, UUID eventId, String message) {
}
