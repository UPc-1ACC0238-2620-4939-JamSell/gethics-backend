package com.jamsell.gethics.veterinary.application.internal.queryservices;

import com.jamsell.gethics.veterinary.application.internal.outboundservices.ClientPatientsLookup;
import com.jamsell.gethics.veterinary.domain.model.exceptions.ClientNotAssignedException;
import com.jamsell.gethics.veterinary.domain.model.queries.GetClientCareHistoryQuery;
import com.jamsell.gethics.veterinary.domain.model.valueobjects.ClientCareEntry;
import com.jamsell.gethics.veterinary.domain.model.valueobjects.PatientInfo;
import com.jamsell.gethics.veterinary.domain.model.valueobjects.VeterinaryAssignmentStatus;
import com.jamsell.gethics.veterinary.domain.services.VeterinaryCareQueryService;
import com.jamsell.gethics.veterinary.infrastructure.persistence.jpa.repositories.CareRecordRepository;
import com.jamsell.gethics.veterinary.infrastructure.persistence.jpa.repositories.VeterinaryAssignmentRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VeterinaryCareQueryServiceImpl implements VeterinaryCareQueryService {

    private final VeterinaryAssignmentRepository assignmentRepository;
    private final CareRecordRepository careRecordRepository;
    private final ClientPatientsLookup clientPatientsLookup;

    public VeterinaryCareQueryServiceImpl(VeterinaryAssignmentRepository assignmentRepository,
                                          CareRecordRepository careRecordRepository,
                                          ClientPatientsLookup clientPatientsLookup) {
        this.assignmentRepository = assignmentRepository;
        this.careRecordRepository = careRecordRepository;
        this.clientPatientsLookup = clientPatientsLookup;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClientCareEntry> handle(GetClientCareHistoryQuery query) {
        var assigned = assignmentRepository.existsByVeterinarianIdAndClientIdAndStatus(
                query.veterinarianId(), query.clientId(), VeterinaryAssignmentStatus.ACTIVE);
        if (!assigned) {
            throw new ClientNotAssignedException(query.veterinarianId(), query.clientId());
        }
        var patients = clientPatientsLookup.findPatientsByClientId(query.clientId());
        if (patients.isEmpty()) {
            return List.of();
        }
        Map<UUID, String> tagsByPatient = patients.stream()
                .collect(Collectors.toMap(PatientInfo::patientId, PatientInfo::tag));
        // Una sola consulta para todos los animales del cliente, de la atencion mas reciente a la mas antigua.
        return careRecordRepository.findByPatientIdInOrderByOccurredAtDesc(tagsByPatient.keySet()).stream()
                .map(record -> new ClientCareEntry(record, tagsByPatient.get(record.getPatientId())))
                .toList();
    }
}
