package com.formula11.model.mercado;

import com.formula11.model.excepciones.DatoInvalidoException;

import java.math.BigDecimal;

/**
 * Precio unitario de una transacción y su origen: la cotización vigente (operaciones con el superusuario)
 * o una oferta P2P (feature 019).
 */
public record PrecioOperacion(BigDecimal precioUnitario, String estrategia, Integer versionCotizacion, Long ofertaId) {

    public static PrecioOperacion deCotizacion(BigDecimal precioUnitario, String estrategia, Integer versionCotizacion) {
        return new PrecioOperacion(precioUnitario, estrategia, versionCotizacion, null);
    }

    /** Operación P2P: al precio de la oferta, sin estrategia ni versión de cotización. */
    public static PrecioOperacion deOferta(BigDecimal precioUnitario, Long ofertaId) {
        DatoInvalidoException.requerido(ofertaId, "La oferta de la transacción es obligatoria");
        return new PrecioOperacion(precioUnitario, null, null, ofertaId);
    }
}
