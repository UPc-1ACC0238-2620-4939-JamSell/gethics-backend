package com.jamsell.gethics.finance.domain.model.queries;

import com.jamsell.gethics.finance.domain.model.valueobjects.FinancialTransactionStatus;
import com.jamsell.gethics.finance.domain.model.valueobjects.FinancialTransactionType;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Both dates null returns the all-time summary; both must be given together to filter by period.
 * US-49: {@code type} y {@code category} son filtros opcionales (null = sin filtrar); se combinan con AND entre si
 * y con el periodo. La categoria se compara sin distinguir mayusculas.
 * US-41: {@code status} filtra por vigente (ACTIVE) o anulado (VOIDED); null equivale a ACTIVE, como antes.
 */
public record GetFinancialSummaryByOwnerQuery(UUID ownerId, LocalDate from, LocalDate to,
                                              FinancialTransactionType type, String category,
                                              FinancialTransactionStatus status) {

    public GetFinancialSummaryByOwnerQuery(UUID ownerId, LocalDate from, LocalDate to) {
        this(ownerId, from, to, null, null, null);
    }

    public GetFinancialSummaryByOwnerQuery(UUID ownerId, LocalDate from, LocalDate to,
                                           FinancialTransactionType type, String category) {
        this(ownerId, from, to, type, category, null);
    }
}
