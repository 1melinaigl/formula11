package com.formula11.dto.cotizaciones;

import com.formula11.service.cotizaciones.RankingResultado;

import java.time.LocalDate;
import java.util.List;

public record RankingPageResponse(int page, int size, long totalElements, int totalPages, String estrategia,
                                  Integer version, LocalDate fecha, List<RankingItemResponse> content) {
    public static RankingPageResponse from(RankingResultado resultado) {
        return new RankingPageResponse(resultado.page(), resultado.size(), resultado.totalElements(),
                resultado.totalPages(), resultado.estrategia(), resultado.version(), resultado.fecha(),
                resultado.items().stream().map(RankingItemResponse::from).toList());
    }
}
