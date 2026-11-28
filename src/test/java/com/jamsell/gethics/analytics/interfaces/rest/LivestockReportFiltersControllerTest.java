package com.jamsell.gethics.analytics.interfaces.rest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jamsell.gethics.analytics.domain.exceptions.ReportDataNotAvailableException;
import com.jamsell.gethics.analytics.domain.model.queries.GetLivestockReportQuery;
import com.jamsell.gethics.analytics.domain.model.valueobjects.FinanceReportSection;
import com.jamsell.gethics.analytics.domain.model.valueobjects.LivestockReport;
import com.jamsell.gethics.analytics.domain.model.valueobjects.ReportMovementType;
import com.jamsell.gethics.analytics.domain.model.valueobjects.ReportSection;
import com.jamsell.gethics.analytics.domain.services.LivestockReportExportService;
import com.jamsell.gethics.analytics.domain.services.LivestockReportQueryService;
import com.jamsell.gethics.shared.interfaces.rest.RestExceptionHandler;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** US-49: filtros opcionales type/category en GET /api/v1/reports y GET /api/v1/reports/export. */
@WebMvcTest(LivestockReportController.class)
@Import(RestExceptionHandler.class)
@WithMockUser
class LivestockReportFiltersControllerTest {

    private static final String URL = "/api/v1/reports";
    private static final String EXPORT_URL = "/api/v1/reports/export";
    private static final LocalDate FROM = LocalDate.of(2026, 3, 1);
    private static final LocalDate TO = LocalDate.of(2026, 3, 31);

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    LivestockReportQueryService queryService;

    @MockitoBean
    LivestockReportExportService exportService;

    private final UUID ownerId = UUID.randomUUID();

    @Test
    void reportForwardsTheFiltersAndEchoesThemInTheResponse() throws Exception {
        var report = new LivestockReport(ownerId, FROM, TO,
                FinanceReportSection.of(BigDecimal.ZERO, new BigDecimal("200.00")),
                ReportSection.limited("m"), ReportSection.limited("m"), ReportMovementType.EXPENSE, "Alimento");
        when(queryService.handle(any(GetLivestockReportQuery.class))).thenReturn(report);

        mockMvc.perform(get(URL).param("ownerId", ownerId.toString()).param("from", "2026-03-01")
                        .param("to", "2026-03-31").param("type", "EXPENSE").param("category", "Alimento"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("EXPENSE"))
                .andExpect(jsonPath("$.category").value("Alimento"))
                .andExpect(jsonPath("$.finance.totalExpense").value(200.00));

        verify(queryService).handle(new GetLivestockReportQuery(ownerId, FROM, TO, ReportMovementType.EXPENSE,
                "Alimento"));
    }

    @Test
    void reportWithoutFiltersKeepsTheOriginalResponseShape() throws Exception {
        var report = new LivestockReport(ownerId, FROM, TO,
                FinanceReportSection.of(new BigDecimal("500.00"), new BigDecimal("120.00")),
                ReportSection.limited("m"), ReportSection.limited("m"));
        when(queryService.handle(any(GetLivestockReportQuery.class))).thenReturn(report);

        mockMvc.perform(get(URL).param("ownerId", ownerId.toString()).param("from", "2026-03-01")
                        .param("to", "2026-03-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").doesNotExist())
                .andExpect(jsonPath("$.category").doesNotExist())
                .andExpect(jsonPath("$.finance.netResult").value(380.00));

        verify(queryService).handle(new GetLivestockReportQuery(ownerId, FROM, TO));
    }

    @Test
    void emptyFilterParametersMeanNoFilter() throws Exception {
        var report = new LivestockReport(ownerId, FROM, TO, FinanceReportSection.limited("m"),
                ReportSection.limited("m"), ReportSection.limited("m"));
        when(queryService.handle(any(GetLivestockReportQuery.class))).thenReturn(report);

        mockMvc.perform(get(URL).param("ownerId", ownerId.toString()).param("from", "2026-03-01")
                        .param("to", "2026-03-31").param("type", "").param("category", "   "))
                .andExpect(status().isOk());

        verify(queryService).handle(new GetLivestockReportQuery(ownerId, FROM, TO));
    }

    @Test
    void invalidTypeIsA400WithAMessageOnBothEndpointsAndNeverReachesTheServices() throws Exception {
        for (var url : new String[] {URL, EXPORT_URL}) {
            mockMvc.perform(get(url).param("ownerId", ownerId.toString()).param("from", "2026-03-01")
                            .param("to", "2026-03-31").param("type", "ALL"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Parametro invalido: type"));
            // Minusculas tampoco se aceptan: los valores son exactamente INCOME o EXPENSE.
            mockMvc.perform(get(url).param("ownerId", ownerId.toString()).param("from", "2026-03-01")
                            .param("to", "2026-03-31").param("type", "income"))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(queryService, exportService);
    }

    @Test
    void exportForwardsTheFiltersAndKeepsTheDownloadHeaders() throws Exception {
        var csv = "﻿Seccion,Indicador,Valor\r\n".getBytes(StandardCharsets.UTF_8);
        when(exportService.export(any(GetLivestockReportQuery.class))).thenReturn(csv);

        mockMvc.perform(get(EXPORT_URL).param("ownerId", ownerId.toString()).param("from", "2026-03-01")
                        .param("to", "2026-03-31").param("type", "INCOME").param("category", "Venta"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"reporte-ganado-2026-03-01-2026-03-31.csv\""))
                .andExpect(content().bytes(csv));

        verify(exportService).export(new GetLivestockReportQuery(ownerId, FROM, TO, ReportMovementType.INCOME,
                "Venta"));
    }

    @Test
    void exportWhereNothingMatchesTheFiltersIsTheExistingJson404() throws Exception {
        when(exportService.export(any(GetLivestockReportQuery.class))).thenThrow(new ReportDataNotAvailableException());

        mockMvc.perform(get(EXPORT_URL).param("ownerId", ownerId.toString()).param("from", "2026-03-01")
                        .param("to", "2026-03-31").param("type", "INCOME").param("category", "Nada"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No hay información disponible para el periodo seleccionado"));
    }
}
