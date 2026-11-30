package com.jamsell.gethics.finance.domain.model.queries;

import com.jamsell.gethics.finance.domain.model.valueobjects.FinancialTransactionType;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Both dates null returns the all-time summary; both must be given together to filter by period.
 * US-49: {@code type} y {@code category} son filtros opcionales (null = sin filtrar); se combinan con AND entre si
 * y con el periodo. La categoria se compara sin distinguir mayusculas.
 */
public record GetFinancialSummaryByOwnerQuery(UUID ownerId, LocalDate from, LocalDate to,
                                              FinancialTransactionType type, String category) {

    public GetFinancialSummaryByOwnerQuery(UUID ownerId, LocalDate from, LocalDate to) {
        this(ownerId, from, to, null, null);
    }
}
