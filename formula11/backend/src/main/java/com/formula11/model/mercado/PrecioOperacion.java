package com.formula11.model.mercado;

import com.formula11.model.excepciones.DatoInvalidoException;

import java.math.BigDecimal;

public record PrecioOperacion(BigDecimal precioUnitario, String estrategia, Integer versionCotizacion, Long ofertaId) {

    public static PrecioOperacion deCotizacion(BigDecimal precioUnitario, String estrategia, Integer versionCotizacion) {
        return new PrecioOperacion(precioUnitario, estrategia, versionCotizacion, null);
    }

    public static PrecioOperacion deOferta(BigDecimal precioUnitario, Long ofertaId) {
        DatoInvalidoException.requerido(ofertaId, "La oferta de la transacción es obligatoria");
        return new PrecioOperacion(precioUnitario, null, null, ofertaId);
    }
}
