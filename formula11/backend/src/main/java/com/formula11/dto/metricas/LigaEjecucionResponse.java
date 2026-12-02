package com.formula11.dto.metricas;

public record LigaEjecucionResponse(String liga, String estado, int partidosCargados,
                                    int partidosOmitidos, int jugadoresVinculados,
                                    int pendientes, String error) {}
