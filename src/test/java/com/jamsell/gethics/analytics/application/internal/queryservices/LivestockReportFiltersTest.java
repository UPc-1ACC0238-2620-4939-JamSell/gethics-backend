package com.jamsell.gethics.analytics.application.internal.queryservices;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jamsell.gethics.analytics.application.internal.exporters.LivestockReportCsvWriter;
import com.jamsell.gethics.analytics.application.internal.outboundservices.FinancialPeriodFigures;
import com.jamsell.gethics.analytics.application.internal.outboundservices.FinancialSummaryLookup;
import com.jamsell.gethics.analytics.application.internal.outboundservices.HealthInsightsLookup;
import com.jamsell.gethics.analytics.application.internal.outboundservices.ProductivityInsightsLookup;
import com.jamsell.gethics.analytics.domain.model.queries.GetLivestockReportQuery;
import com.jamsell.gethics.analytics.domain.model.valueobjects.FinanceReportSection;
import com.jamsell.gethics.analytics.domain.model.valueobjects.LivestockReport;
import com.jamsell.gethics.analytics.domain.model.valueobjects.ReportMovementType;
import com.jamsell.gethics.analytics.domain.model.valueobjects.ReportSection;
import com.jamsell.gethics.analytics.infrastructure.acl.FinanceSummaryAdapter;
import com.jamsell.gethics.finance.application.internal.queryservices.FinancialManagementQueryServiceImpl;
import com.jamsell.gethics.finance.domain.model.aggregates.FinancialManagement;
import com.jamsell.gethics.finance.domain.model.queries.GetFinancialSummaryByOwnerQuery;
import com.jamsell.gethics.finance.domain.model.valueobjects.FinancialPeriodSummary;
import com.jamsell.gethics.finance.domain.model.valueobjects.FinancialTransactionType;
import com.jamsell.gethics.finance.domain.services.FinancialManagementQueryService;
import com.jamsell.gethics.finance.infrastructure.persistence.jpa.repositories.FinancialManagementRepository;
import com.jamsell.gethics.finance.infrastructure.persistence.jpa.repositories.FinancialTransactionRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

/** US-49: piezas de aplicacion/ACL/finance que llevan los filtros type/category del reporte hasta el CSV. */
class LivestockReportFiltersTest {

    private static final UUID OWNER = UUID.randomUUID();
    private static final LocalDate FROM = LocalDate.of(2026, 3, 1);
    private static final LocalDate TO = LocalDate.of(2026, 3, 31);

    @Test
    void blankOrMissingCategoryNormalizesToNoFilterAndTheCategoryIsTrimmed() {
        assertNull(new GetLivestockReportQuery(OWNER, FROM, TO, null, "   ").category());
        assertNull(new GetLivestockReportQuery(OWNER, FROM, TO, null, "").category());
        assertNull(new GetLivestockReportQuery(OWNER, FROM, TO, null, null).category());
        assertEquals("Alimento", new GetLivestockReportQuery(OWNER, FROM, TO, null, "  Alimento ").category());
        assertEquals(new GetLivestockReportQuery(OWNER, FROM, TO), new GetLivestockReportQuery(OWNER, FROM, TO,
                null, " "));
    }

    @Test
    void reportServiceAsksFinanceWithTheFiltersAndCarriesThemInTheReport() {
        var finance = mock(FinancialSummaryLookup.class);
        var health = mock(HealthInsightsLookup.class);
        var productivity = mock(ProductivityInsightsLookup.class);
        when(finance.findSummary(OWNER, FROM, TO, ReportMovementType.EXPENSE, "Alimento"))
                .thenReturn(new FinancialPeriodFigures(BigDecimal.ZERO, new BigDecimal("200.00"), 2));
        var service = new LivestockReportQueryServiceImpl(finance, health, productivity);

        var report = service.handle(new GetLivestockReportQuery(OWNER, FROM, TO, ReportMovementType.EXPENSE,
                "Alimento"));

        assertEquals(new BigDecimal("-200.00"), report.finance().netResult());
        assertEquals(ReportMovementType.EXPENSE, report.type());
        assertEquals("Alimento", report.category());
    }

    @Test
    void invertedRangeIsStillRejectedBeforeAnyLookupEvenWithFilters() {
        var finance = mock(FinancialSummaryLookup.class);
        var service = new LivestockReportQueryServiceImpl(finance, mock(HealthInsightsLookup.class),
                mock(ProductivityInsightsLookup.class));

        assertThrows(IllegalArgumentException.class,
                () -> service.handle(new GetLivestockReportQuery(OWNER, TO, FROM, ReportMovementType.INCOME, "x")));
        verify(finance, never()).findSummary(any(), any(), any(), any(), any());
    }

    @Test
    void adapterTranslatesTheReportTypeToTheFinanceTypeAndPassesTheCategory() {
        var queryService = mock(FinancialManagementQueryService.class);
        var expected = new GetFinancialSummaryByOwnerQuery(OWNER, FROM, TO, FinancialTransactionType.INCOME, "Venta");
        when(queryService.handle(expected))
                .thenReturn(new FinancialPeriodSummary(new BigDecimal("500.00"), BigDecimal.ZERO,
                        new BigDecimal("500.00"), new FinancialManagement(OWNER).getTransactions()));

        var figures = new FinanceSummaryAdapter(queryService).findSummary(OWNER, FROM, TO, ReportMovementType.INCOME,
                "Venta");

        assertEquals(new BigDecimal("500.00"), figures.totalIncome());
        verify(queryService).handle(expected);
    }

    @Test
    void csvStatesTheAppliedFiltersOnlyWhenThereAreAnyAndEscapesTheCategory() {
        var writer = new LivestockReportCsvWriter();
        var finance = FinanceReportSection.of(BigDecimal.ZERO, new BigDecimal("10.00"));
        var limited = ReportSection.limited("m");
        var filtered = new String(writer.write(new LivestockReport(OWNER, FROM, TO, finance, limited, limited,
                ReportMovementType.EXPENSE, "Heno, pacas")), StandardCharsets.UTF_8);
        var plain = new String(writer.write(new LivestockReport(OWNER, FROM, TO, finance, limited, limited)),
                StandardCharsets.UTF_8);

        assertTrue(filtered.contains("Reporte,Tipo de movimiento,EXPENSE\r\n"));
        assertTrue(filtered.contains("Reporte,Categoria,\"Heno, pacas\"\r\n"));
        assertTrue(!plain.contains("Tipo de movimiento") && !plain.contains("Categoria"));
    }

    @Test
    void financeFiltersGoToTheDatabaseAndTheUnfilteredPathIsUntouched() {
        var managements = mock(FinancialManagementRepository.class);
        var transactions = mock(FinancialTransactionRepository.class);
        var management = new FinancialManagement(OWNER);
        when(managements.findByOwnerId(OWNER)).thenReturn(Optional.of(management));
        when(transactions.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of());
        var service = new FinancialManagementQueryServiceImpl(managements, transactions);

        service.handle(new GetFinancialSummaryByOwnerQuery(OWNER, FROM, TO, FinancialTransactionType.EXPENSE, null));
        verify(transactions).findAll(any(Specification.class), eq(Sort.by(Sort.Direction.DESC, "occurredOn")));
        verify(transactions, never()).findByFinancialManagementIdAndOccurredOnBetweenOrderByOccurredOnDesc(any(),
                any(), any());

        service.handle(new GetFinancialSummaryByOwnerQuery(OWNER, FROM, TO));
        verify(transactions).findByFinancialManagementIdAndOccurredOnBetweenOrderByOccurredOnDesc(any(), eq(FROM),
                eq(TO));
    }
}
