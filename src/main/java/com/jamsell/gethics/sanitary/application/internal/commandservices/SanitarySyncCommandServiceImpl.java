package com.jamsell.gethics.sanitary.application.internal.commandservices;

import com.jamsell.gethics.sanitary.domain.exceptions.FutureEventDateException;
import com.jamsell.gethics.sanitary.domain.exceptions.PastScheduledDateException;
import com.jamsell.gethics.sanitary.domain.exceptions.SanitaryEventRequestConflictException;
import com.jamsell.gethics.sanitary.domain.model.commands.RegisterSanitaryEventCommand;
import com.jamsell.gethics.sanitary.domain.model.commands.ScheduleSanitaryEventCommand;
import com.jamsell.gethics.sanitary.domain.model.commands.SyncSanitaryEventsCommand;
import com.jamsell.gethics.sanitary.domain.model.commands.SyncSanitaryOperationItem;
import com.jamsell.gethics.sanitary.domain.model.valueobjects.SanitaryEventCreation;
import com.jamsell.gethics.sanitary.domain.model.valueobjects.SanitaryOperationKind;
import com.jamsell.gethics.sanitary.domain.model.valueobjects.SanitarySyncOutcome;
import com.jamsell.gethics.sanitary.domain.model.valueobjects.SanitarySyncStatus;
import com.jamsell.gethics.sanitary.domain.services.ClinicalHistoryCommandService;
import com.jamsell.gethics.sanitary.domain.services.SanitarySyncCommandService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * US-40. Deliberately NOT @Transactional: every call to ClinicalHistoryCommandService opens its own transaction,
 * so one failing item cannot roll back the items that were fine.
 */
@Service
public class SanitarySyncCommandServiceImpl implements SanitarySyncCommandService {

    private final ClinicalHistoryCommandService commandService;

    public SanitarySyncCommandServiceImpl(ClinicalHistoryCommandService commandService) {
        this.commandService = commandService;
    }

    @Override
    public List<SanitarySyncOutcome> handle(SyncSanitaryEventsCommand command) {
        return command.items().stream().map(this::sync).toList();
    }

    private SanitarySyncOutcome sync(SyncSanitaryOperationItem item) {
        var missing = missingField(item);
        if (missing != null) {
            return outcome(item, SanitarySyncStatus.REJECTED, missing);
        }
        try {
            SanitaryEventCreation creation = create(item);
            var status = creation.created() ? SanitarySyncStatus.CREATED : SanitarySyncStatus.DUPLICATE;
            return new SanitarySyncOutcome(item.clientRequestId(), status, creation.event().getId(), null);
        } catch (SanitaryEventRequestConflictException ex) {
            return outcome(item, SanitarySyncStatus.CONFLICT, ex.getMessage());
        } catch (FutureEventDateException ex) {
            return outcome(item, SanitarySyncStatus.REJECTED, ex.getMessage());
        } catch (PastScheduledDateException ex) {
            return outcome(item, SanitarySyncStatus.REJECTED, ex.getMessage());
        }
    }

    private SanitaryEventCreation create(SyncSanitaryOperationItem item) {
        if (item.kind() == SanitaryOperationKind.REGISTER) {
            return commandService.handle(new RegisterSanitaryEventCommand(
                    item.animalId(), item.type(), item.occurredAt(), item.description(), item.clientRequestId()));
        }
        return commandService.handle(new ScheduleSanitaryEventCommand(
                item.animalId(), item.type(), item.scheduledDate(), item.description(), item.clientRequestId()));
    }

    private String missingField(SyncSanitaryOperationItem item) {
        if (item.kind() == null || item.animalId() == null || item.type() == null || item.clientRequestId() == null) {
            return "kind, animalId, type and clientRequestId are required";
        }
        if (item.kind() == SanitaryOperationKind.REGISTER && item.occurredAt() == null) {
            return "occurredAt is required to register an event";
        }
        if (item.kind() == SanitaryOperationKind.SCHEDULE && item.scheduledDate() == null) {
            return "scheduledDate is required to schedule an event";
        }
        return null;
    }

    private SanitarySyncOutcome outcome(SyncSanitaryOperationItem item, SanitarySyncStatus status, String message) {
        return new SanitarySyncOutcome(item.clientRequestId(), status, null, message);
    }
}
