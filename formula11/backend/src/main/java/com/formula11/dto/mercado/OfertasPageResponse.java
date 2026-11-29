package com.formula11.dto.mercado;

import com.formula11.service.mercado.PaginaOfertas;
import java.util.List;

/** Página de ofertas P2P, con el mismo formato de paginación que el resto de la API. */
public record OfertasPageResponse(
        List<OfertaResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {
    public OfertasPageResponse {
        content = List.copyOf(content);
    }

    public static OfertasPageResponse from(PaginaOfertas pagina, Long solicitanteId) {
        return new OfertasPageResponse(
                pagina.contenido().stream().map(oferta -> OfertaResponse.from(oferta, solicitanteId)).toList(),
                pagina.page(),
                pagina.size(),
                pagina.totalElements(),
                pagina.totalPages());
    }
}
