package com.formula11.service.metricas;

import com.formula11.adapter.whoscored.PartidoWhoScoredResumen;
import com.formula11.model.jugadores.Jugador;
import com.formula11.model.metricas.MetricaPartido;
import com.formula11.model.metricas.PartidoExterno;
import com.formula11.model.metricas.PendienteVinculacion;
import com.formula11.model.whoscored.MatchCentreParser;
import com.formula11.persistence.metricas.MetricaPartidoRepository;
import com.formula11.persistence.metricas.PartidoExternoRepository;
import com.formula11.persistence.metricas.PendienteVinculacionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class GuardadoPartidoService {
    static final String FUENTE = "WHOSCORED";
    private final PartidoExternoRepository partidoRepository;
    private final MetricaPartidoRepository metricaRepository;
    private final PendienteVinculacionRepository pendienteRepository;
    private final JugadorVinculacionService vinculacionService;
    private final Clock clock;

    public GuardadoPartidoService(PartidoExternoRepository partidoRepository,
                                  MetricaPartidoRepository metricaRepository,
                                  PendienteVinculacionRepository pendienteRepository,
                                  JugadorVinculacionService vinculacionService, Clock clock) {
        this.partidoRepository = partidoRepository;
        this.metricaRepository = metricaRepository;
        this.pendienteRepository = pendienteRepository;
        this.vinculacionService = vinculacionService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public boolean yaCargado(long idExterno) {
        return existePartido(idExterno);
    }

    @Transactional
    public CargaPartidoService.ResultadoPartido guardar(PartidoWhoScoredResumen resumen,
                                                        MatchCentreParser.Partido partido) {
        if (existePartido(resumen.idExterno())) {
            return new CargaPartidoService.ResultadoPartido(false, 0, 0);
        }
        Instant ahora = Instant.now(clock);
        PartidoExterno externo = crearPartidoExterno(resumen, ahora);
        List<MatchCentreParser.Jugador> jugadores = partido.jugadores();
        int vinculados = 0;
        for (MatchCentreParser.Jugador jugador : jugadores) {
            if (guardarJugador(jugador, resumen, externo, ahora)) {
                vinculados++;
            }
        }
        return new CargaPartidoService.ResultadoPartido(true, vinculados, jugadores.size() - vinculados);
    }

    private boolean existePartido(long idExterno) {
        return partidoRepository.existsByFuenteAndIdExterno(FUENTE, String.valueOf(idExterno));
    }

    private PartidoExterno crearPartidoExterno(PartidoWhoScoredResumen resumen, Instant ahora) {
        return partidoRepository.save(new PartidoExterno(FUENTE, String.valueOf(resumen.idExterno()),
                resumen.liga(), resumen.startTime().toLocalDate(), resumen.equipoLocal(),
                resumen.equipoVisitante(), ahora));
    }

    private boolean guardarJugador(MatchCentreParser.Jugador datos, PartidoWhoScoredResumen resumen,
                                   PartidoExterno externo, Instant ahora) {
        var vinculo = vinculacionService.vincular(datos, resumen.liga());
        if (!vinculo.vinculado()) {
            registrarPendiente(datos, resumen, ahora);
            return false;
        }
        guardarMetrica(vinculo.jugador(), datos, externo);
        return true;
    }

    private void guardarMetrica(Jugador jugador, MatchCentreParser.Jugador datos, PartidoExterno externo) {
        MetricaPartido metrica = MetricaPartido.builder(jugador, externo.getFechaPartido())
                .minutos(datos.minutos())
                .titular(datos.titular())
                .goles(datos.goles())
                .asistencias(datos.asistencias())
                .tiros(datos.tiros())
                .pasesClave(datos.pasesClave())
                .regates(datos.regates())
                .entradas(datos.entradas())
                .intercepciones(datos.intercepciones())
                .amarillas(datos.amarillas())
                .rojas(datos.rojas())
                .atajadas(datos.atajadas())
                .golesRecibidos(datos.golesRecibidos())
                .vallaInvicta(datos.vallaInvicta())
                .rating(datos.rating())
                .fuente(FUENTE)
                .build();
        metrica.asociarPartidoExterno(externo);
        metricaRepository.save(metrica);
    }

    private void registrarPendiente(MatchCentreParser.Jugador datos, PartidoWhoScoredResumen resumen,
                                    Instant ahora) {
        String whoscoredId = String.valueOf(datos.playerId());
        if (!pendienteRepository.existsByFuenteAndWhoscoredIdAndResueltoFalse(FUENTE, whoscoredId)) {
            pendienteRepository.save(new PendienteVinculacion(FUENTE, whoscoredId, datos.nombre(),
                    datos.equipo(), resumen.liga(), ahora));
        }
    }
}
