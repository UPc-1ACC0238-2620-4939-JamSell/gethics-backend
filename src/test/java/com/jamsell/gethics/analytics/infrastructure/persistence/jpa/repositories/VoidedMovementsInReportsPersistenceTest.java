package com.jamsell.gethics.analytics.infrastructure.persistence.jpa.repositories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jamsell.gethics.analytics.application.internal.exporters.LivestockReportCsvWriter;
import com.jamsell.gethics.analytics.application.internal.queryservices.LivestockReportExportServiceImpl;
import com.jamsell.gethics.analytics.application.internal.queryservices.LivestockReportQueryServiceImpl;
import com.jamsell.gethics.analytics.domain.exceptions.ReportDataNotAvailableException;
import com.jamsell.gethics.analytics.domain.model.queries.GetLivestockReportQuery;
import com.jamsell.gethics.analytics.domain.model.valueobjects.ReportMovementType;
import com.jamsell.gethics.analytics.infrastructure.acl.FinanceSummaryAdapter;
import com.jamsell.gethics.analytics.infrastructure.acl.LivestockHealthInsightsAdapter;
import com.jamsell.gethics.analytics.infrastructure.acl.LivestockProductivityInsightsAdapter;
import com.jamsell.gethics.analytics.interfaces.rest.LivestockReportController;
import com.jamsell.gethics.finance.application.internal.commandservices.FinancialManagementCommandServiceImpl;
import com.jamsell.gethics.finance.application.internal.queryservices.FinancialManagementQueryServiceImpl;
import com.jamsell.gethics.finance.domain.model.aggregates.FinancialManagement;
import com.jamsell.gethics.finance.domain.model.commands.VoidTransactionCommand;
import com.jamsell.gethics.finance.domain.model.valueobjects.FinancialTransactionType;
import com.jamsell.gethics.finance.infrastructure.persistence.jpa.repositories.FinancialManagementRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * US-31 x US-20/39/49 contra PostgreSQL real: un movimiento anulado "deja de sumar" (contrato de US-31) y por tanto
 * no cuenta en el reporte del ganado ni en su CSV, con o sin los filtros de US-49. Los movimientos se anulan con el
 * comando real de US-31 y se consulta con el controlador real (GET /api/v1/reports y /export).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({FinancialManagementQueryServiceImpl.class, FinancialManagementCommandServiceImpl.class,
        FinanceSummaryAdapter.class, LivestockHealthInsightsAdapter.class,
        LivestockProductivityInsightsAdapter.class, LivestockReportQueryServiceImpl.class,
        LivestockReportExportServiceImpl.class, LivestockReportCsvWriter.class})
@TestPropertySource(properties = {"spring.datasource.hikari.maximum-pool-size=2",
        "spring.datasource.hikari.minimum-idle=1"})
class VoidedMovementsInReportsPersistenceTest {

    private static final LocalDate FROM = LocalDate.of(2026, 3, 1);
    private static final LocalDate TO = LocalDate.of(2026, 3, 31);

    @Autowired
    FinancialManagementRepository financialManagements;
    @Autowired
    FinancialManagementCommandServiceImpl commands;
    @Autowired
    LivestockReportQueryServiceImpl reportService;
    @Autowired
    LivestockReportExportServiceImpl exportService;
    @Autowired
    EntityManager em;

    private MockMvc mockMvc;
    private UUID owner;
    private String feed;
    private String vet;

    @BeforeEach
    void seed() {
        mockMvc = MockMvcBuilders.standaloneSetup(new LivestockReportController(reportService, exportService)).build();
        owner = UUID.randomUUID();
        var suffix = UUID.randomUUID().toString().substring(0, 8);
        feed = "Alimento-" + suffix;
        vet = "Veterinario-" + suffix;

        var management = new FinancialManagement(owner);
        management.register(FinancialTransactionType.INCOME, new BigDecimal("500.00"), "Venta",
                LocalDate.of(2026, 3, 5), null);
        var voidedIncome = management.register(FinancialTransactionType.INCOME, new BigDecimal("300.00"), "Venta",
                LocalDate.of(2026, 3, 6), null);
        management.register(FinancialTransactionType.EXPENSE, new BigDecimal("120.00"), feed,
                LocalDate.of(2026, 3, 10), null);
        var voidedFeed = management.register(FinancialTransactionType.EXPENSE, new BigDecimal("70.00"), feed,
                LocalDate.of(2026, 3, 11), null);
        var voidedVet = management.register(FinancialTransactionType.EXPENSE, new BigDecimal("40.00"), vet,
                LocalDate.of(2026, 3, 12), null);
        financialManagements.saveAndFlush(management);

        for (var transaction : java.util.List.of(voidedIncome, voidedFeed, voidedVet)) {
            var id = transaction.getId();
            commands.handle(new VoidTransactionCommand(id));
        }
        em.flush();
        em.clear();
    }

    private String params() {
        return "?ownerId=" + owner + "&from=2026-03-01&to=2026-03-31";
    }

    @Test
    void reportJsonIgnoresVoidedMovementsWithoutFilters() throws Exception {
        mockMvc.perform(get("/api/v1/reports" + params()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.finance.totalIncome").value(500.00))
                .andExpect(jsonPath("$.finance.totalExpense").value(120.00))
                .andExpect(jsonPath("$.finance.netResult").value(380.00));
    }

    @Test
    void reportJsonIgnoresVoidedMovementsWithTypeAndCategoryFilters() throws Exception {
        mockMvc.perform(get("/api/v1/reports" + params() + "&type=EXPENSE"))
                .andExpect(jsonPath("$.finance.totalExpense").value(120.00))
                .andExpect(jsonPath("$.finance.totalIncome").value(0));
        mockMvc.perform(get("/api/v1/reports" + params() + "&type=INCOME"))
                .andExpect(jsonPath("$.finance.totalIncome").value(500.00));
        mockMvc.perform(get("/api/v1/reports" + params() + "&category=" + feed.toUpperCase()))
                .andExpect(jsonPath("$.finance.totalExpense").value(120.00));
        mockMvc.perform(get("/api/v1/reports" + params() + "&type=EXPENSE&category=" + feed))
                .andExpect(jsonPath("$.finance.totalExpense").value(120.00));
    }

    @Test
    void aCategoryWhoseOnlyMovementsAreVoidedHasNoData() throws Exception {
        mockMvc.perform(get("/api/v1/reports" + params() + "&category=" + vet))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.finance.limitedData").value(true));
        assertThrows(ReportDataNotAvailableException.class, () -> exportService.export(
                new GetLivestockReportQuery(owner, FROM, TO, null, vet)));
    }

    @Test
    void aPeriodWhoseOnlyMovementsAreVoidedHasNoData() throws Exception {
        // 6 de marzo: solo existe el ingreso anulado de 300.
        mockMvc.perform(get("/api/v1/reports?ownerId=" + owner + "&from=2026-03-06&to=2026-03-06"))
                .andExpect(jsonPath("$.finance.limitedData").value(true));
    }

    @Test
    void csvExportIgnoresVoidedMovementsAndMatchesTheJsonReport() throws Exception {
        for (var filters : new String[] {"", "&type=EXPENSE", "&type=INCOME", "&category=" + feed,
                "&type=EXPENSE&category=" + feed}) {
            var csv = new String(mockMvc.perform(get("/api/v1/reports/export" + params() + filters))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray(),
                    StandardCharsets.UTF_8);
            var json = mockMvc.perform(get("/api/v1/reports" + params() + filters)).andReturn().getResponse()
                    .getContentAsString();

            var expectedExpense = filters.contains("type=INCOME") ? "0" : "120.00";
            var expectedIncome = filters.contains("type=EXPENSE") || filters.contains("category=") ? "0" : "500.00";
            assertTrue(csv.contains("Finanzas,Egresos totales," + expectedExpense + "\r\n"), filters + "\n" + csv);
            assertTrue(csv.contains("Finanzas,Ingresos totales," + expectedIncome + "\r\n"), filters + "\n" + csv);
            var expectedNet = new BigDecimal(expectedIncome).subtract(new BigDecimal(expectedExpense)).toPlainString();
            assertTrue(csv.contains("Finanzas,Resultado neto," + expectedNet + "\r\n"), filters + "\n" + csv);
            assertTrue(json.contains("\"totalExpense\":" + (expectedExpense.equals("0") ? "0" : "120.00")), json);
        }
    }

    @Test
    void ownerScopeStillHolds() throws Exception {
        var otherOwner = UUID.randomUUID();
        var theirs = new FinancialManagement(otherOwner);
        theirs.register(FinancialTransactionType.EXPENSE, new BigDecimal("999.00"), feed, LocalDate.of(2026, 3, 10),
                null);
        financialManagements.saveAndFlush(theirs);

        var report = reportService.handle(new GetLivestockReportQuery(owner, FROM, TO, ReportMovementType.EXPENSE,
                feed));

        assertEquals(new BigDecimal("120.00"), report.finance().totalExpense());
    }
}
