package com.jamsell.gethics.analytics.domain.model.valueobjects;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Read model de US-20 (reportes y estadisticas del ganado) para el rango [from, to] de un ganadero.
 * US-49: {@code type} y {@code category} son los filtros aplicados (null = sin filtrar), para que la vista y el
 * archivo exportado digan con que criterios se calcularon.
 */
public record LivestockReport(
        UUID ownerId,
        LocalDate from,
        LocalDate to,
        FinanceReportSection finance,
        ReportSection health,
        ReportSection productivity,
        ReportMovementType type,
        String category) {

    public LivestockReport(UUID ownerId, LocalDate from, LocalDate to, FinanceReportSection finance,
                           ReportSection health, ReportSection productivity) {
        this(ownerId, from, to, finance, health, productivity, null, null);
    }

    /** US-39: true si al menos una seccion tiene datos reales (no es solo el aviso de "datos aun limitados"). */
    public boolean hasAnyData() {
        return !finance.limitedData() || !health.limitedData() || !productivity.limitedData();
    }
}
