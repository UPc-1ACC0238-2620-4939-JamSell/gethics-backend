package com.jamsell.gethics.sanitary.domain.model.commands;

import com.jamsell.gethics.sanitary.domain.model.valueobjects.SanitaryEventType;
import com.jamsell.gethics.sanitary.domain.model.valueobjects.SanitaryOperationKind;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** US-40: occurredAt is used by REGISTER, scheduledDate by SCHEDULE. */
public record SyncSanitaryOperationItem(
        SanitaryOperationKind kind,
        UUID animalId,
        SanitaryEventType type,
        LocalDateTime occurredAt,
        LocalDate scheduledDate,
        String description,
        UUID clientRequestId) {
}
