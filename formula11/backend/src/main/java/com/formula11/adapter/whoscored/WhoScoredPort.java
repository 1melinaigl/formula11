package com.formula11.adapter.whoscored;

import com.formula11.model.jugadores.Liga;

import java.time.YearMonth;
import java.util.List;

public interface WhoScoredPort {
    List<PartidoWhoScoredResumen> listarPartidos(Liga liga, YearMonth mes);

    DatosPartidoWhoScored obtenerDatos(long partidoId);

    default void finalizarCarga() {
    }
}
