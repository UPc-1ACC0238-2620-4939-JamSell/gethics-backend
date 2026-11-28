package com.jamsell.gethics.analytics.interfaces.rest;

import com.jamsell.gethics.analytics.domain.exceptions.ReportDataNotAvailableException;
import com.jamsell.gethics.analytics.domain.model.queries.GetLivestockReportQuery;
import com.jamsell.gethics.analytics.domain.model.valueobjects.ReportMovementType;
import com.jamsell.gethics.analytics.domain.services.LivestockReportExportService;
import com.jamsell.gethics.analytics.domain.services.LivestockReportQueryService;
import com.jamsell.gethics.analytics.interfaces.rest.resources.LivestockReportResource;
import com.jamsell.gethics.analytics.interfaces.rest.transform.LivestockReportResourceAssembler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * US-20: reportes y estadisticas del ganado por rango de fechas. US-39: exportacion del mismo reporte en CSV.
 */
@Tag(name = "Analytics")
@RestController
@RequestMapping("/api/v1/reports")
public class LivestockReportController {

    static final MediaType TEXT_CSV_UTF8 = MediaType.parseMediaType("text/csv;charset=UTF-8");

    private static final String TYPE_DOC = "US-49, opcional: INCOME o EXPENSE. Solo cuentan los movimientos de ese tipo "
            + "(el otro total queda en 0). Otro valor responde 400.";
    private static final String CATEGORY_DOC = "US-49, opcional: categoria del movimiento (por ejemplo Alimento), sin "
            + "distinguir mayusculas. Vacio = sin filtrar.";
    private static final String FILTER_DOC = " Filtros opcionales (US-49) type y category: se combinan con AND entre "
            + "si, con el periodo y con el ownerId; sin ellos el resultado es el de siempre. Los totales se calculan "
            + "solo con los movimientos filtrados.";

    private final LivestockReportQueryService queryService;
    private final LivestockReportExportService exportService;

    public LivestockReportController(LivestockReportQueryService queryService,
                                     LivestockReportExportService exportService) {
        this.queryService = queryService;
        this.exportService = exportService;
    }

    @Operation(summary = "Reporte y estadisticas del ganado",
            description = "US-20: indicadores de salud, productividad y finanzas del ganadero en el rango from-to (formato yyyy-MM-dd)." + FILTER_DOC)
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Reporte generado"),
        @ApiResponse(responseCode = "400", description = "Rango invalido (from posterior a to), parametros ausentes o type invalido"),
        @ApiResponse(responseCode = "404", description = "No hay datos suficientes para el periodo")
    })
    @GetMapping
    public ResponseEntity<LivestockReportResource> getReport(
            @RequestParam UUID ownerId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = TYPE_DOC) @RequestParam(required = false) ReportMovementType type,
            @Parameter(description = CATEGORY_DOC) @RequestParam(required = false) String category) {
        var report = queryService.handle(new GetLivestockReportQuery(ownerId, from, to, type, category));
        return ResponseEntity.ok(LivestockReportResourceAssembler.toResourceFromEntity(report));
    }

    /** US-39: descarga el reporte del periodo como archivo CSV. */
    @Operation(summary = "Exportar el reporte del ganado en CSV",
            description = "US-39: descarga el mismo reporte del periodo como archivo CSV (text/csv, UTF-8) con Content-Disposition attachment." + FILTER_DOC
                    + " Con los mismos filtros, el CSV contiene las mismas cifras que GET /api/v1/reports. Si ningun "
                    + "movimiento cumple los filtros no hay datos: responde 404 con message.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Archivo CSV del reporte"),
        @ApiResponse(responseCode = "400", description = "Rango invalido (from posterior a to), parametros ausentes o type invalido"),
        @ApiResponse(responseCode = "404", description = "No hay datos suficientes para el periodo")
    })
    @GetMapping("/export")
    public ResponseEntity<byte[]> exportReport(
            @RequestParam UUID ownerId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = TYPE_DOC) @RequestParam(required = false) ReportMovementType type,
            @Parameter(description = CATEGORY_DOC) @RequestParam(required = false) String category) {
        var csv = exportService.export(new GetLivestockReportQuery(ownerId, from, to, type, category));
        var fileName = "reporte-ganado-" + from + "-" + to + ".csv";
        return ResponseEntity.ok()
                .contentType(TEXT_CSV_UTF8)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(fileName).build()
                        .toString())
                .body(csv);
    }

    // Los errores fijan JSON explicitamente: asi tambien llegan como JSON a un cliente que pidio text/csv.
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleInvalidArgument(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("message", exception.getMessage()));
    }

    /** US-49: un type fuera de INCOME/EXPENSE (o una fecha mal escrita) es un 400 con el mensaje comun del proyecto. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, String>> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("message", "Parametro invalido: " + exception.getName()));
    }

    @ExceptionHandler(ReportDataNotAvailableException.class)
    public ResponseEntity<Map<String, String>> handleNoData(ReportDataNotAvailableException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("message", exception.getMessage()));
    }
}
