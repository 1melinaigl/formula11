package com.formula11.dto.mercado;

import com.formula11.dto.jugadores.JugadorResponse;
import com.formula11.model.mercado.Oferta;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Oferta P2P del contrato de la feature 019. Del publicador solo se muestra el nombre; {@code propia} indica si la
 * publicó el usuario que consulta.
 */
public record OfertaResponse(
        Long id,
        String tipo,
        JugadorResponse jugador,
        String publicador,
        int cantidadTotal,
        int cantidadPendiente,
        BigDecimal precioUnitario,
        BigDecimal importePendiente,
        String estado,
        Instant fechaCreacion,
        Instant fechaCierre,
        boolean propia
) {
    public static OfertaResponse from(Oferta oferta, Long solicitanteId) {
        return new OfertaResponse(
                oferta.getId(),
                oferta.getTipo().name(),
                JugadorResponse.from(oferta.getJugador()),
                oferta.getUsuario().getNombre(),
                oferta.getCantidadTotal(),
                oferta.getCantidadPendiente(),
                oferta.getPrecioUnitario(),
                oferta.importePendiente(),
                oferta.getEstado().name(),
                oferta.getFechaCreacion(),
                oferta.getFechaCierre(),
                oferta.esDe(solicitanteId));
    }
}
