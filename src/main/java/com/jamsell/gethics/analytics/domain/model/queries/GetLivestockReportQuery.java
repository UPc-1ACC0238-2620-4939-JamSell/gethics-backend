package com.jamsell.gethics.analytics.domain.model.queries;

import com.jamsell.gethics.analytics.domain.model.valueobjects.ReportMovementType;
import java.time.LocalDate;
import java.util.UUID;

/**
 * US-20: reporte de salud, productividad y finanzas del ganado de un ganadero, para el rango [from, to].
 * US-49: {@code type} y {@code category} filtran los movimientos financieros que alimentan el reporte (y por tanto
 * tambien el CSV de US-39). Son opcionales; una categoria vacia o en blanco equivale a no filtrar.
 */
public record GetLivestockReportQuery(UUID ownerId, LocalDate from, LocalDate to, ReportMovementType type,
                                      String category) {

    public GetLivestockReportQuery {
        category = category == null || category.isBlank() ? null : category.strip();
    }

    public GetLivestockReportQuery(UUID ownerId, LocalDate from, LocalDate to) {
        this(ownerId, from, to, null, null);
    }
}
