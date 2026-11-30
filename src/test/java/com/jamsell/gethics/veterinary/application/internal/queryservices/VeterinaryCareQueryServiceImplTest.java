package com.jamsell.gethics.veterinary.application.internal.queryservices;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jamsell.gethics.veterinary.application.internal.outboundservices.ClientPatientsLookup;
import com.jamsell.gethics.veterinary.domain.model.aggregates.CareRecord;
import com.jamsell.gethics.veterinary.domain.model.commands.RegisterCareCommand;
import com.jamsell.gethics.veterinary.domain.model.exceptions.ClientNotAssignedException;
import com.jamsell.gethics.veterinary.domain.model.queries.GetClientCareHistoryQuery;
import com.jamsell.gethics.veterinary.domain.model.valueobjects.PatientInfo;
import com.jamsell.gethics.veterinary.domain.model.valueobjects.VeterinaryAssignmentStatus;
import com.jamsell.gethics.veterinary.infrastructure.persistence.jpa.repositories.CareRecordRepository;
import com.jamsell.gethics.veterinary.infrastructure.persistence.jpa.repositories.VeterinaryAssignmentRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class VeterinaryCareQueryServiceImplTest {

    private final VeterinaryAssignmentRepository assignmentRepository = mock(VeterinaryAssignmentRepository.class);
    private final CareRecordRepository careRecordRepository = mock(CareRecordRepository.class);
    private final ClientPatientsLookup patientsLookup = mock(ClientPatientsLookup.class);
    private final VeterinaryCareQueryServiceImpl service =
            new VeterinaryCareQueryServiceImpl(assignmentRepository, careRecordRepository, patientsLookup);

    private final UUID veterinarianId = UUID.randomUUID();
    private final UUID clientId = UUID.randomUUID();

    private void givenAssignedClient() {
        when(assignmentRepository.existsByVeterinarianIdAndClientIdAndStatus(
                veterinarianId, clientId, VeterinaryAssignmentStatus.ACTIVE)).thenReturn(true);
    }

    private CareRecord careFor(UUID patientId, String diagnosis) {
        return new CareRecord(new RegisterCareCommand(UUID.randomUUID(), veterinarianId, patientId,
                diagnosis, "Antibiotic", null, null));
    }

    @Test
    void throwsWhenClientIsNotAssigned() {
        when(assignmentRepository.existsByVeterinarianIdAndClientIdAndStatus(
                veterinarianId, clientId, VeterinaryAssignmentStatus.ACTIVE)).thenReturn(false);

        assertThrows(ClientNotAssignedException.class,
                () -> service.handle(new GetClientCareHistoryQuery(veterinarianId, clientId)));
        verify(careRecordRepository, never()).findByPatientIdInOrderByOccurredAtDesc(any());
    }

    @Test
    void returnsEmptyListWhenClientHasNoAnimals() {
        givenAssignedClient();
        when(patientsLookup.findPatientsByClientId(clientId)).thenReturn(List.of());

        var result = service.handle(new GetClientCareHistoryQuery(veterinarianId, clientId));

        assertTrue(result.isEmpty());
        verify(careRecordRepository, never()).findByPatientIdInOrderByOccurredAtDesc(any());
    }

    @Test
    void returnsEmptyListWhenAnimalsHaveNoCare() {
        givenAssignedClient();
        var patientId = UUID.randomUUID();
        when(patientsLookup.findPatientsByClientId(clientId))
                .thenReturn(List.of(new PatientInfo(patientId, "Lola", "MX-1", "Holstein", "ACTIVE")));
        when(careRecordRepository.findByPatientIdInOrderByOccurredAtDesc(any())).thenReturn(List.of());

        var result = service.handle(new GetClientCareHistoryQuery(veterinarianId, clientId));

        assertTrue(result.isEmpty());
    }

    @Test
    void returnsCareWithTheTagOfEachAnimal() {
        givenAssignedClient();
        var first = UUID.randomUUID();
        var second = UUID.randomUUID();
        when(patientsLookup.findPatientsByClientId(clientId)).thenReturn(List.of(
                new PatientInfo(first, "Lola", "MX-1", "Holstein", "ACTIVE"),
                new PatientInfo(second, "Paca", "MX-2", "Brown Swiss", "ACTIVE")));
        when(careRecordRepository.findByPatientIdInOrderByOccurredAtDesc(any()))
                .thenReturn(List.of(careFor(second, "Mastitis"), careFor(first, "Cojera")));

        var result = service.handle(new GetClientCareHistoryQuery(veterinarianId, clientId));

        assertEquals(2, result.size());
        assertEquals("MX-2", result.get(0).patientTag());
        assertEquals("Mastitis", result.get(0).record().getDiagnosis());
        assertEquals("MX-1", result.get(1).patientTag());
    }
}
