package com.jamsell.gethics.sanitary.interfaces.rest.resources;

import com.jamsell.gethics.sanitary.domain.model.valueobjects.SanitaryEventType;
import com.jamsell.gethics.sanitary.domain.model.valueobjects.SanitaryOperationKind;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record SyncSanitaryOperationResource(
        @NotNull SanitaryOperationKind kind,
        @NotNull UUID animalId,
        @NotNull SanitaryEventType type,
        LocalDateTime occurredAt,
        LocalDate scheduledDate,
        @Size(max = 1000) String description,
        @NotNull UUID clientRequestId) {
}
