package com.jamsell.gethics.analytics.infrastructure.persistence.jpa.repositories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jamsell.gethics.analytics.application.internal.exporters.LivestockReportCsvWriter;
import com.jamsell.gethics.analytics.application.internal.queryservices.LivestockReportExportServiceImpl;
import com.jamsell.gethics.analytics.application.internal.queryservices.LivestockReportQueryServiceImpl;
import com.jamsell.gethics.analytics.domain.exceptions.ReportDataNotAvailableException;
import com.jamsell.gethics.analytics.domain.model.queries.GetLivestockReportQuery;
import com.jamsell.gethics.analytics.domain.model.valueobjects.LivestockReport;
import com.jamsell.gethics.analytics.domain.model.valueobjects.ReportMovementType;
import com.jamsell.gethics.analytics.infrastructure.acl.FinanceSummaryAdapter;
import com.jamsell.gethics.analytics.infrastructure.acl.LivestockHealthInsightsAdapter;
import com.jamsell.gethics.analytics.infrastructure.acl.LivestockProductivityInsightsAdapter;
import com.jamsell.gethics.finance.application.internal.queryservices.FinancialManagementQueryServiceImpl;
import com.jamsell.gethics.finance.domain.model.aggregates.FinancialManagement;
import com.jamsell.gethics.finance.domain.model.entities.FinancialTransaction;
import com.jamsell.gethics.finance.domain.model.queries.GetFinancialSummaryByOwnerQuery;
import com.jamsell.gethics.finance.domain.model.valueobjects.FinancialTransactionType;
import com.jamsell.gethics.finance.domain.services.FinancialManagementQueryService;
import com.jamsell.gethics.finance.infrastructure.persistence.jpa.repositories.FinancialManagementRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

/**
 * US-49 contra PostgreSQL real: los filtros type/category se aplican en SQL, el reporte (US-20) y el CSV (US-39)
 * usan los mismos criterios y el propietario sigue acotando los datos. Cada test hace rollback y usa un propietario
 * y categorias aleatorias, asi que no depende de otros datos de la base. Pool de 2 conexiones: ver
 * DeviceReadingsPersistenceTest.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({FinancialManagementQueryServiceImpl.class, FinanceSummaryAdapter.class,
        LivestockHealthInsightsAdapter.class, LivestockProductivityInsightsAdapter.class,
        LivestockReportQueryServiceImpl.class, LivestockReportExportServiceImpl.class,
        LivestockReportCsvWriter.class})
@TestPropertySource(properties = {"spring.datasource.hikari.maximum-pool-size=2",
        "spring.datasource.hikari.minimum-idle=1"})
class LivestockReportFilterPersistenceTest {

    private static final LocalDate FROM = LocalDate.of(2026, 3, 1);
    private static final LocalDate TO = LocalDate.of(2026, 3, 31);

    @Autowired
    FinancialManagementRepository financialManagements;
    @Autowired
    EntityManager em;
    @Autowired
    LivestockReportQueryServiceImpl reportService;
    @Autowired
    LivestockReportExportServiceImpl exportService;
    @Autowired
    FinancialManagementQueryService financeService;

    private UUID owner;
    private UUID otherOwner;
    private String feed;
    private String sale;
    private String vet;

    @BeforeEach
    void seed() {
        owner = UUID.randomUUID();
        otherOwner = UUID.randomUUID();
        var suffix = UUID.randomUUID().toString().substring(0, 8);
        feed = "Alimento-" + suffix;
        sale = "Venta-" + suffix;
        vet = "Veterinario-" + suffix;

        var mine = new FinancialManagement(owner);
        mine.register(FinancialTransactionType.INCOME, new BigDecimal("500.00"), sale, LocalDate.of(2026, 3, 5), null);
        mine.register(FinancialTransactionType.EXPENSE, new BigDecimal("120.00"), feed, LocalDate.of(2026, 3, 10),
                null);
        // Misma categoria con otras mayusculas: el filtro no distingue mayusculas.
        mine.register(FinancialTransactionType.EXPENSE, new BigDecimal("80.00"), feed.toLowerCase(),
                LocalDate.of(2026, 3, 15), null);
        mine.register(FinancialTransactionType.EXPENSE, new BigDecimal("30.00"), vet, LocalDate.of(2026, 3, 20), null);
        // Fuera del periodo.
        mine.register(FinancialTransactionType.INCOME, new BigDecimal("900.00"), sale, LocalDate.of(2026, 4, 2), null);
        financialManagements.save(mine);

        // Otro propietario con la MISMA categoria: nunca debe aparecer en el reporte de `owner`.
        var theirs = new FinancialManagement(otherOwner);
        theirs.register(FinancialTransactionType.INCOME, new BigDecimal("7000.00"), sale, LocalDate.of(2026, 3, 12),
                null);
        theirs.register(FinancialTransactionType.EXPENSE, new BigDecimal("999.00"), feed, LocalDate.of(2026, 3, 12),
                null);
        financialManagements.save(theirs);
        em.flush();
        em.clear();
    }

    private LivestockReport report(UUID who, ReportMovementType type, String category) {
        return reportService.handle(new GetLivestockReportQuery(who, FROM, TO, type, category));
    }

    private static void assertZero(BigDecimal value) {
        assertEquals(0, value.compareTo(BigDecimal.ZERO), "esperaba 0 y fue " + value);
    }

    @Test
    void withoutFiltersTheReportKeepsTheOriginalPeriodTotals() {
        var report = report(owner, null, null);

        assertEquals(new BigDecimal("500.00"), report.finance().totalIncome());
        assertEquals(new BigDecimal("230.00"), report.finance().totalExpense());
        assertEquals(new BigDecimal("270.00"), report.finance().netResult());
        assertNull(report.type());
        assertNull(report.category());
    }

    @Test
    void typeFilterCountsOnlyThatTypeOfMovement() {
        var expenses = report(owner, ReportMovementType.EXPENSE, null);
        var incomes = report(owner, ReportMovementType.INCOME, null);

        assertZero(expenses.finance().totalIncome());
        assertEquals(new BigDecimal("230.00"), expenses.finance().totalExpense());
        assertEquals(new BigDecimal("500.00"), incomes.finance().totalIncome());
        assertZero(incomes.finance().totalExpense());
        assertEquals(ReportMovementType.EXPENSE, expenses.type());
    }

    @Test
    void categoryFilterIsCaseInsensitiveAndIgnoresOtherCategories() {
        var report = report(owner, null, feed.toUpperCase());

        assertEquals(new BigDecimal("200.00"), report.finance().totalExpense());
        assertZero(report.finance().totalIncome());
        assertEquals(feed.toUpperCase(), report.category());
    }

    @Test
    void combinedFiltersAreAnded() {
        var report = report(owner, ReportMovementType.EXPENSE, vet);

        assertEquals(new BigDecimal("30.00"), report.finance().totalExpense());
        assertZero(report.finance().totalIncome());
        assertFalse(report.finance().limitedData());
    }

    @Test
    void combinedFiltersWithNoMatchGiveTheLimitedDataNotice() {
        var report = report(owner, ReportMovementType.INCOME, feed);

        assertTrue(report.finance().limitedData());
        assertFalse(report.hasAnyData());
    }

    @Test
    void filtersNeverLeakOtherOwnersMovements() {
        assertEquals(new BigDecimal("200.00"), report(owner, null, feed).finance().totalExpense());
        assertEquals(new BigDecimal("999.00"), report(otherOwner, null, feed).finance().totalExpense());
        assertEquals(new BigDecimal("7000.00"),
                report(otherOwner, ReportMovementType.INCOME, null).finance().totalIncome());
    }

    @Test
    void ownerWithoutFinancialManagementGetsTheLimitedDataNotice() {
        assertTrue(report(UUID.randomUUID(), ReportMovementType.INCOME, feed).finance().limitedData());
    }

    @Test
    void filteredMovementsKeepTheNewestFirstOrderAndStayInsideThePeriod() {
        var summary = financeService.handle(new GetFinancialSummaryByOwnerQuery(owner, FROM, TO,
                FinancialTransactionType.EXPENSE, null));

        assertEquals(List.of(LocalDate.of(2026, 3, 20), LocalDate.of(2026, 3, 15), LocalDate.of(2026, 3, 10)),
                summary.transactions().stream().map(FinancialTransaction::getOccurredOn).toList());
    }

    @Test
    void filtersAlsoWorkWithoutAPeriod() {
        var summary = financeService.handle(new GetFinancialSummaryByOwnerQuery(owner, null, null,
                FinancialTransactionType.INCOME, sale));

        assertEquals(new BigDecimal("1400.00"), summary.totalIncome());
        assertEquals(2, summary.transactions().size());
    }

    @Test
    void theCsvCarriesTheSameFiguresAsTheReportForEveryFilterCombination() {
        var types = new ReportMovementType[] {null, ReportMovementType.INCOME, ReportMovementType.EXPENSE};
        var categories = new String[] {null, feed, vet, sale.toLowerCase()};
        var exported = 0;
        for (var type : types) {
            for (var category : categories) {
                var query = new GetLivestockReportQuery(owner, FROM, TO, type, category);
                var report = reportService.handle(query);
                if (!report.hasAnyData()) {
                    assertThrows(ReportDataNotAvailableException.class, () -> exportService.export(query));
                    continue;
                }
                exported++;
                var csv = csvRows(exportService.export(query));
                var label = type + "/" + category;
                assertEquals(report.finance().totalIncome().toPlainString(), csv.get("Finanzas|Ingresos totales"),
                        label);
                assertEquals(report.finance().totalExpense().toPlainString(), csv.get("Finanzas|Egresos totales"),
                        label);
                assertEquals(report.finance().netResult().toPlainString(), csv.get("Finanzas|Resultado neto"), label);
                assertEquals(type == null ? null : type.name(), csv.get("Reporte|Tipo de movimiento"), label);
                assertEquals(category, csv.get("Reporte|Categoria"), label);
            }
        }
        assertTrue(exported > 0);
    }

    @Test
    void theCsvOnlyHasTheFilteredFiguresAndLeavesTheUnfilteredFormatUntouched() {
        var filtered = exportService.export(new GetLivestockReportQuery(owner, FROM, TO,
                ReportMovementType.EXPENSE, feed));
        var unfiltered = csvRows(exportService.export(new GetLivestockReportQuery(owner, FROM, TO)));
        var rows = csvRows(filtered);

        assertEquals("0", rows.get("Finanzas|Ingresos totales"));
        assertEquals("200.00", rows.get("Finanzas|Egresos totales"));
        assertEquals("-200.00", rows.get("Finanzas|Resultado neto"));
        assertFalse(new String(filtered, StandardCharsets.UTF_8).contains("500.00"));
        assertFalse(unfiltered.containsKey("Reporte|Tipo de movimiento"));
        assertFalse(unfiltered.containsKey("Reporte|Categoria"));
        assertEquals("500.00", unfiltered.get("Finanzas|Ingresos totales"));
    }

    @Test
    void exportWithFiltersThatMatchNothingHasNoData() {
        assertThrows(ReportDataNotAvailableException.class, () -> exportService.export(
                new GetLivestockReportQuery(owner, FROM, TO, ReportMovementType.INCOME, feed)));
    }

    /** Lee el CSV generado y lo indexa por "Seccion|Indicador" (los valores de este reporte no llevan comas). */
    private static Map<String, String> csvRows(byte[] csv) {
        var text = new String(csv, StandardCharsets.UTF_8);
        assertTrue(text.startsWith("﻿Seccion,Indicador,Valor\r\n"));
        var rows = new LinkedHashMap<String, String>();
        for (var line : text.substring(1).split("\r\n")) {
            var cells = line.split(",", -1);
            rows.put(cells[0] + "|" + cells[1], cells[2]);
        }
        return rows;
    }
}
