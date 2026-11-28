package com.jamsell.gethics.veterinary.interfaces.rest;

import com.jamsell.gethics.veterinary.domain.model.exceptions.ClientNotAssignedException;
import com.jamsell.gethics.veterinary.domain.model.queries.GetClientCareHistoryQuery;
import com.jamsell.gethics.veterinary.domain.services.VeterinaryCareQueryService;
import com.jamsell.gethics.veterinary.interfaces.rest.resources.ClientCareHistoryResource;
import com.jamsell.gethics.veterinary.interfaces.rest.resources.ClientCareResource;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Veterinary")
@RestController
@RequestMapping("/api/v1/vet/clients")
public class VeterinaryClientCareController {

    private static final String NO_CARE_MESSAGE = "No care records";

    private final VeterinaryCareQueryService queryService;

    public VeterinaryClientCareController(VeterinaryCareQueryService queryService) {
        this.queryService = queryService;
    }

    @Operation(summary = "Consultar el historial de atenciones de un cliente",
            description = "US-45: atenciones veterinarias registradas a los animales activos del cliente, de la mas reciente a la mas antigua, con el arete del animal, el diagnostico y el tratamiento. El cliente debe estar asignado al veterinario.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Atenciones del cliente (puede venir vacio con un mensaje)"),
        @ApiResponse(responseCode = "400", description = "clientId o veterinarianId con formato invalido"),
        @ApiResponse(responseCode = "403", description = "El cliente no esta asignado a este veterinario")
    })
    @GetMapping("/{clientId}/care")
    public ResponseEntity<ClientCareHistoryResource> getCareHistory(@PathVariable UUID clientId,
                                                                    @RequestParam UUID veterinarianId) {
        var care = queryService.handle(new GetClientCareHistoryQuery(veterinarianId, clientId)).stream()
                .map(entry -> new ClientCareResource(
                        entry.record().getId(),
                        entry.record().getPatientId(),
                        entry.patientTag(),
                        entry.record().getDiagnosis(),
                        entry.record().getTreatment(),
                        entry.record().getNextControlDate(),
                        entry.record().getOccurredAt()))
                .toList();
        var message = care.isEmpty() ? NO_CARE_MESSAGE : null;
        return ResponseEntity.ok(new ClientCareHistoryResource(care, message));
    }

    @ExceptionHandler(ClientNotAssignedException.class)
    public ResponseEntity<Map<String, String>> handleNotAssigned(ClientNotAssignedException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", exception.getMessage()));
    }
}
