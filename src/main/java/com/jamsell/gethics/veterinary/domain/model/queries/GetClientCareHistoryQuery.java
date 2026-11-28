package com.jamsell.gethics.veterinary.domain.model.queries;

import java.util.UUID;

public record GetClientCareHistoryQuery(UUID veterinarianId, UUID clientId) {
}
