package com.formula11.dto.mercado;

import com.formula11.model.mercado.Transaccion;
import com.formula11.model.usuarios.Usuario;
import com.formula11.service.mercado.ResultadoOperacion;
import com.formula11.dto.jugadores.JugadorResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.math.RoundingMode;

public record OperacionResponse(
        Long id,
        String tipo,
        JugadorResponse jugador,
        int cantidad,
        BigDecimal precioUnitario,
        BigDecimal total,
        BigDecimal saldoPosterior,
        String contraparte,
        Instant fecha,
        String estrategia,
        Integer version
) {
    public static OperacionResponse from(ResultadoOperacion resultado) {
        return from(resultado.transaccion(), resultado.saldoPosterior());
    }

    public static OperacionResponse from(Transaccion transaccion, BigDecimal saldoPosterior) {
        return new OperacionResponse(
                transaccion.getId(),
                transaccion.getTipo().name(),
                JugadorResponse.from(transaccion.getJugador()),
                transaccion.getCantidad(),
                transaccion.getPrecioUnitario(),
                transaccion.getTotal(),
                saldoPosterior.setScale(4, RoundingMode.HALF_UP),
                contraparte(transaccion),
                transaccion.getFecha(),
                transaccion.getEstrategia(),
                transaccion.getVersionCotizacion());
    }

    /** "superusuario" en las operaciones con el mercado; en las P2P (feature 019), el nombre del otro usuario. */
    private static String contraparte(Transaccion transaccion) {
        Usuario contraparte = transaccion.getContraparte();
        return contraparte.esSuperusuario() ? "superusuario" : contraparte.getNombre();
    }
}
