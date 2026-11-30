package com.jamsell.gethics.analytics.interfaces.rest.resources;

import com.jamsell.gethics.analytics.domain.model.valueobjects.ReportMovementType;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;
import java.util.UUID;

/** {@code type} y {@code category} (US-49) solo aparecen cuando se aplico ese filtro. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LivestockReportResource(
        UUID ownerId,
        LocalDate from,
        LocalDate to,
        ReportMovementType type,
        String category,
        FinanceReportSectionResource finance,
        ReportSectionResource health,
        ReportSectionResource productivity) {
}
