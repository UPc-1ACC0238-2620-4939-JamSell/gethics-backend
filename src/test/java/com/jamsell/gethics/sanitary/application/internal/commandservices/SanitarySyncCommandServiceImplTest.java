package com.jamsell.gethics.sanitary.application.internal.commandservices;

import com.jamsell.gethics.sanitary.domain.exceptions.FutureEventDateException;
import com.jamsell.gethics.sanitary.domain.exceptions.SanitaryEventRequestConflictException;
import com.jamsell.gethics.sanitary.domain.model.commands.RegisterSanitaryEventCommand;
import com.jamsell.gethics.sanitary.domain.model.commands.SyncSanitaryEventsCommand;
import com.jamsell.gethics.sanitary.domain.model.commands.SyncSanitaryOperationItem;
import com.jamsell.gethics.sanitary.domain.model.entities.SanitaryEvent;
import com.jamsell.gethics.sanitary.domain.model.valueobjects.SanitaryEventCreation;
import com.jamsell.gethics.sanitary.domain.model.valueobjects.SanitaryEventType;
import com.jamsell.gethics.sanitary.domain.model.valueobjects.SanitaryOperationKind;
import com.jamsell.gethics.sanitary.domain.model.valueobjects.SanitarySyncStatus;
import com.jamsell.gethics.sanitary.domain.services.ClinicalHistoryCommandService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SanitarySyncCommandServiceImplTest {

    @Mock
    private ClinicalHistoryCommandService commandService;

    private SanitarySyncCommandServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SanitarySyncCommandServiceImpl(commandService);
    }

    private SyncSanitaryOperationItem register(UUID clientRequestId, LocalDateTime occurredAt) {
        return new SyncSanitaryOperationItem(SanitaryOperationKind.REGISTER, UUID.randomUUID(),
                SanitaryEventType.VACCINATION, occurredAt, null, "Aftosa", clientRequestId);
    }

    private SanitaryEvent eventWithId(UUID id) {
        var event = mock(SanitaryEvent.class);
        when(event.getId()).thenReturn(id);
        return event;
    }

    @Test
    void aNewOperationIsCreated() {
        var eventId = UUID.randomUUID();
        var requestId = UUID.randomUUID();
        var event = eventWithId(eventId);
        when(commandService.handle(any(RegisterSanitaryEventCommand.class)))
                .thenReturn(new SanitaryEventCreation(event, true));

        var results = service.handle(new SyncSanitaryEventsCommand(List.of(register(requestId, LocalDateTime.now().minusDays(1)))));

        assertEquals(1, results.size());
        assertEquals(SanitarySyncStatus.CREATED, results.get(0).status());
        assertEquals(eventId, results.get(0).eventId());
        assertEquals(requestId, results.get(0).clientRequestId());
    }

    @Test
    void anIdenticalRetryIsReportedAsDuplicate() {
        var event = eventWithId(UUID.randomUUID());
        when(commandService.handle(any(RegisterSanitaryEventCommand.class)))
                .thenReturn(new SanitaryEventCreation(event, false));

        var results = service.handle(new SyncSanitaryEventsCommand(
                List.of(register(UUID.randomUUID(), LocalDateTime.now().minusDays(1)))));

        assertEquals(SanitarySyncStatus.DUPLICATE, results.get(0).status());
    }

    @Test
    void aConflictDoesNotStopTheOtherItems() {
        var conflict = register(UUID.randomUUID(), LocalDateTime.now().minusDays(1));
        var fine = register(UUID.randomUUID(), LocalDateTime.now().minusDays(2));
        var event = eventWithId(UUID.randomUUID());
        when(commandService.handle(any(RegisterSanitaryEventCommand.class)))
                .thenThrow(mock(SanitaryEventRequestConflictException.class))
                .thenReturn(new SanitaryEventCreation(event, true));

        var results = service.handle(new SyncSanitaryEventsCommand(List.of(conflict, fine)));

        assertEquals(SanitarySyncStatus.CONFLICT, results.get(0).status());
        assertEquals(SanitarySyncStatus.CREATED, results.get(1).status());
    }

    @Test
    void aFutureDateIsRejected() {
        when(commandService.handle(any(RegisterSanitaryEventCommand.class))).thenThrow(new FutureEventDateException());

        var results = service.handle(new SyncSanitaryEventsCommand(
                List.of(register(UUID.randomUUID(), LocalDateTime.now().plusDays(5)))));

        assertEquals(SanitarySyncStatus.REJECTED, results.get(0).status());
        assertNull(results.get(0).eventId());
    }

    @Test
    void anOperationWithoutItsDateIsRejectedWithoutTouchingTheDomain() {
        var results = service.handle(new SyncSanitaryEventsCommand(List.of(register(UUID.randomUUID(), null))));

        assertEquals(SanitarySyncStatus.REJECTED, results.get(0).status());
        verify(commandService, never()).handle(any(RegisterSanitaryEventCommand.class));
    }
}
