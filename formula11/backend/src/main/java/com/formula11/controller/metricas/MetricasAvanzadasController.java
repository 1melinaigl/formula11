package com.formula11.controller.metricas;

import com.formula11.dto.metricas.MetricasAvanzadasResponse;
import com.formula11.service.metricas.MetricasAvanzadasService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** Endpoint de la feature 017: tablero de métricas avanzadas del mercado, solo para el superusuario. */
@RestController
@RequestMapping("/api/metricas/avanzadas")
@PreAuthorize("hasRole('SUPERUSUARIO')")
@Tag(name = "Métricas avanzadas", description = "Tablero del mercado para el superusuario")
public class MetricasAvanzadasController {
    private final MetricasAvanzadasService service;

    public MetricasAvanzadasController(MetricasAvanzadasService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Métricas avanzadas del mercado",
            description = "Volumen operado por día o semana (superusuario y P2P), top 10 de jugadores más negociados "
                    + "y de mayores subas y bajas de cotización, usuarios activos, ranking de portfolios y "
                    + "porcentaje de aciertos de las señales. Por defecto, los últimos 30 días por día.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Tablero del período")
    @ApiResponse(responseCode = "400", description = "Período inválido o agrupación desconocida")
    @ApiResponse(responseCode = "401", description = "Autenticación requerida")
    @ApiResponse(responseCode = "403", description = "Solo el superusuario")
    public MetricasAvanzadasResponse metricas(
            @Parameter(description = "Inicio del período, inclusive (yyyy-MM-dd); por defecto, 30 días antes de hasta")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @Parameter(description = "Fin del período, inclusive (yyyy-MM-dd); por defecto, hoy")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @Parameter(description = "dia o semana; por defecto, dia")
            @RequestParam(required = false) String agrupacion) {
        return MetricasAvanzadasResponse.from(service.calcular(desde, hasta, agrupacion));
    }
}
