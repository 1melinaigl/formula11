package com.formula11.dto.metricas;

import java.time.Instant;

public record PendienteVinculacion(String whoscoredId, String nombre, String equipo,
                                   String liga, Instant detectadoEn) {}
