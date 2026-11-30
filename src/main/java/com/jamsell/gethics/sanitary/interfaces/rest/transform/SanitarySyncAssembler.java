package com.jamsell.gethics.sanitary.interfaces.rest.transform;

import com.jamsell.gethics.sanitary.domain.model.commands.SyncSanitaryEventsCommand;
import com.jamsell.gethics.sanitary.domain.model.commands.SyncSanitaryOperationItem;
import com.jamsell.gethics.sanitary.domain.model.valueobjects.SanitarySyncOutcome;
import com.jamsell.gethics.sanitary.interfaces.rest.resources.SanitarySyncResponseResource;
import com.jamsell.gethics.sanitary.interfaces.rest.resources.SanitarySyncResultResource;
import com.jamsell.gethics.sanitary.interfaces.rest.resources.SyncSanitaryEventsResource;

import java.util.List;

public final class SanitarySyncAssembler {

    private SanitarySyncAssembler() {
    }

    public static SyncSanitaryEventsCommand toCommand(SyncSanitaryEventsResource resource) {
        var items = resource.operations().stream()
                .map(op -> new SyncSanitaryOperationItem(op.kind(), op.animalId(), op.type(), op.occurredAt(),
                        op.scheduledDate(), op.description(), op.clientRequestId()))
                .toList();
        return new SyncSanitaryEventsCommand(items);
    }

    public static SanitarySyncResponseResource toResource(List<SanitarySyncOutcome> outcomes) {
        var results = outcomes.stream()
                .map(o -> new SanitarySyncResultResource(o.clientRequestId(), o.status(), o.eventId(), o.message()))
                .toList();
        return new SanitarySyncResponseResource(results);
    }
}
