package com.jamsell.gethics.sanitary.domain.model.valueobjects;

import java.util.UUID;

public record SanitarySyncOutcome(UUID clientRequestId, SanitarySyncStatus status, UUID eventId, String message) {
}
