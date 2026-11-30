package com.jamsell.gethics.sanitary.interfaces.rest.transform;

import com.jamsell.gethics.sanitary.domain.services.SanitarySyncCommandService;
import com.jamsell.gethics.sanitary.interfaces.rest.resources.SanitarySyncResponseResource;
import com.jamsell.gethics.sanitary.interfaces.rest.resources.SyncSanitaryEventsResource;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Sanitary")
@RestController
@RequestMapping("/api/v1/sanitary-events")
public class SanitarySyncController {

    private final SanitarySyncCommandService syncService;

    public SanitarySyncController(SanitarySyncCommandService syncService) {
        this.syncService = syncService;
    }

    @Operation(summary = "Sincronizar eventos sanitarios pendientes",
            description = "US-40: reenvia por lote (hasta 100) los eventos registrados o programados sin conexion. Cada "
                    + "operacion responde CREATED, DUPLICATE (reintento idempotente), CONFLICT (mismo clientRequestId con "
                    + "otros datos) o REJECTED (datos invalidos). Un error en un item no afecta a los demas y el lote se "
                    + "puede repetir sin duplicar eventos.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Resultado por operacion, en el mismo orden"),
            @ApiResponse(responseCode = "400", description = "Lote vacio, de mas de 100 operaciones o con campos ausentes")
    })
    @PostMapping("/sync")
    public SanitarySyncResponseResource sync(@Valid @RequestBody SyncSanitaryEventsResource resource) {
        return SanitarySyncAssembler.toResource(syncService.handle(SanitarySyncAssembler.toCommand(resource)));
    }
}

