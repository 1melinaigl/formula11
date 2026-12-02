package com.formula11.service.mercado;

import com.formula11.model.mercado.Oferta;

import java.util.List;

public record PaginaOfertas(List<Oferta> contenido, int page, int size, long totalElements, int totalPages) {
    public PaginaOfertas {
        contenido = List.copyOf(contenido);
    }
}
