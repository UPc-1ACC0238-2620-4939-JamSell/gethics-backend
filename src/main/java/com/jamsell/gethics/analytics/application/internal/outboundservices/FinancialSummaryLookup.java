package com.jamsell.gethics.analytics.application.internal.outboundservices;

import com.jamsell.gethics.analytics.domain.model.valueobjects.ReportMovementType;
import java.time.LocalDate;
import java.util.UUID;

public interface FinancialSummaryLookup {

    /** {@code type} y {@code category} son opcionales (null = sin filtrar). */
    FinancialPeriodFigures findSummary(UUID ownerId, LocalDate from, LocalDate to, ReportMovementType type,
                                       String category);

    default FinancialPeriodFigures findSummary(UUID ownerId, LocalDate from, LocalDate to) {
        return findSummary(ownerId, from, to, null, null);
    }
}
