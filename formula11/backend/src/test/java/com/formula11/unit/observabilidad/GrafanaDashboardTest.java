package com.formula11.unit.observabilidad;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GrafanaDashboardTest {
    private static final String DATASOURCE_UID = "formula11-prometheus";
    private static final Path DASHBOARD_PATH = Path.of(
            "docker", "prometheus", "grafana", "dashboards", "formula11.json");
    private static final Set<String> REQUIRED_PANELS = Set.of(
            "Pedidos HTTP por endpoint y estado",
            "Latencia HTTP media por endpoint",
            "Errores HTTP 4xx",
            "Errores HTTP 5xx",
            "Operaciones de mercado por tipo",
            "Duración de recálculo de cotizaciones",
            "Memoria usada de la JVM",
            "CPU del proceso JVM",
            "Conexiones Hikari a la base de datos");
    private static final Set<String> REQUIRED_METRICS = Set.of(
            "http_server_requests_seconds_count",
            "http_server_requests_seconds_sum",
            "formula11_mercado_operaciones_total",
            "formula11_cotizaciones_recalculo_seconds_count",
            "formula11_cotizaciones_recalculo_seconds_sum",
            "formula11_cotizaciones_recalculo_seconds_max",
            "jvm_memory_used_bytes",
            "process_cpu_usage",
            "hikaricp_connections_active",
            "hikaricp_connections_idle",
            "hikaricp_connections_pending",
            "hikaricp_connections_max");

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void dashboardTienePanelesYMetricasEsperadosYReferenciaDatasourceProvisionado() throws IOException {
        JsonNode dashboard = objectMapper.readTree(Files.readString(DASHBOARD_PATH));
        JsonNode panels = dashboard.path("panels");

        assertEquals("Formula11", dashboard.path("title").asText());
        assertEquals("formula11", dashboard.path("uid").asText());
        assertTrue(panels.isArray(), "El dashboard debe declarar sus paneles");

        Set<String> panelTitles = new HashSet<>();
        Set<String> queryExpressions = new HashSet<>();
        for (JsonNode panel : panels) {
            panelTitles.add(panel.path("title").asText());
            assertEquals(
                    DATASOURCE_UID,
                    panel.path("datasource").path("uid").asText(),
                    "Cada panel debe referenciar el datasource provisionado");

            JsonNode targets = panel.path("targets");
            assertTrue(targets.isArray(), "Cada panel debe declarar sus consultas");
            for (JsonNode target : targets) {
                queryExpressions.add(target.path("expr").asText());
            }
        }

        assertTrue(panelTitles.containsAll(REQUIRED_PANELS), "Faltan paneles requeridos");
        String allQueries = String.join("\n", queryExpressions);
        for (String metric : REQUIRED_METRICS) {
            assertTrue(allQueries.contains(metric), "Falta la métrica " + metric);
        }
    }
}
