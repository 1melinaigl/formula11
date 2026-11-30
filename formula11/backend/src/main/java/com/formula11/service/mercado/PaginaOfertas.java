package com.formula11.service.mercado;

import com.formula11.model.mercado.Oferta;

import java.util.List;

/** Página de ofertas P2P que devuelve {@link OfertaService} (feature 019). */
public record PaginaOfertas(List<Oferta> contenido, int page, int size, long totalElements, int totalPages) {
    public PaginaOfertas {
        contenido = List.copyOf(contenido);
    }
}
