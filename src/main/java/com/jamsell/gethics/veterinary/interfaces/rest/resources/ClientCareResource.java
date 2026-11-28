package com.jamsell.gethics.veterinary.interfaces.rest.resources;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ClientCareResource(
        UUID id,
        UUID patientId,
        String patientTag,
        String diagnosis,
        String treatment,
        LocalDate nextControlDate,
        Instant occurredAt) {
}
