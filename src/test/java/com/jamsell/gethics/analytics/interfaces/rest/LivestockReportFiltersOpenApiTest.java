package com.jamsell.gethics.analytics.interfaces.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * US-49: el OpenAPI generado documenta los filtros type y category de los dos endpoints del reporte. Usa el
 * PostgreSQL de las pruebas (el mismo que el resto de la suite); no escribe datos.
 */
@SpringBootTest(properties = {"spring.datasource.hikari.maximum-pool-size=2",
        "spring.datasource.hikari.minimum-idle=1"})
@AutoConfigureMockMvc
class LivestockReportFiltersOpenApiTest {

    @Autowired
    MockMvc mvc;

    @Test
    void typeAndCategoryAreDocumentedAsOptionalOnBothReportEndpoints() throws Exception {
        var body = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
        var paths = new ObjectMapper().readTree(body).get("paths");

        for (var path : List.of("/api/v1/reports", "/api/v1/reports/export")) {
            var operation = paths.get(path).get("get");
            var type = parameter(operation, "type");
            var category = parameter(operation, "category");

            assertFalse(type.path("required").asBoolean(false), path);
            assertEquals(List.of("INCOME", "EXPENSE"),
                    type.get("schema").get("enum").valueStream().map(JsonNode::asText).toList(), path);
            assertTrue(type.path("description").asText().contains("INCOME o EXPENSE"), path);
            assertFalse(category.path("required").asBoolean(false), path);
            assertTrue(category.path("description").asText().contains("sin distinguir mayusculas"), path);
            assertTrue(operation.path("description").asText().contains("Filtros opcionales (US-49)"), path);
            assertTrue(operation.path("responses").has("400"), path);
        }
    }

    private static JsonNode parameter(JsonNode operation, String name) {
        for (var parameter : operation.get("parameters")) {
            if (name.equals(parameter.path("name").asText())) {
                return parameter;
            }
        }
        throw new AssertionError("parametro no documentado: " + name);
    }
}
