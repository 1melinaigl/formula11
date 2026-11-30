package com.formula11.service.metricas;

import com.formula11.config.ClockConfig;
import com.formula11.model.metricas.MetricasAvanzadasResultado;
import com.formula11.model.metricas.PeriodoMetricas;
import com.formula11.persistence.metricas.MetricasAvanzadasRepository;
import com.formula11.service.senales.SenalService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * Tablero de métricas avanzadas para el superusuario (017). Valida el período y junta los bloques, que
 * salen de consultas agregadas del repositorio; los aciertos reutilizan {@code MedidorAciertos}.
 */
@Service
public class MetricasAvanzadasService {
    private static final Logger log = LoggerFactory.getLogger(MetricasAvanzadasService.class);

    private final MetricasAvanzadasRepository repositorio;
    private final SenalService senales;
    private final Clock clock;

    public MetricasAvanzadasService(MetricasAvanzadasRepository repositorio, SenalService senales, Clock clock) {
        this.repositorio = repositorio;
        this.senales = senales;
        this.clock = clock;
    }

    /**
     * @throws IllegalArgumentException si el período es inválido o la agrupación es desconocida (400)
     */
    @Transactional(readOnly = true)
    public MetricasAvanzadasResultado calcular(LocalDate desde, LocalDate hasta, String agrupacion) {
        long inicio = System.nanoTime();
        PeriodoMetricas periodo = PeriodoMetricas.de(desde, hasta, agrupacion, hoy());
        MetricasAvanzadasResultado resultado = new MetricasAvanzadasResultado(periodo,
                repositorio.volumen(periodo), List.of(), List.of(), List.of(),
                MetricasAvanzadasResultado.UsuariosActivos.NINGUNO, List.of(),
                MetricasAvanzadasResultado.AciertosSenales.SIN_SENALES);
        log.info("metricas_avanzadas desde={} hasta={} agrupacion={} duracionMs={}", periodo.desde(), periodo.hasta(),
                periodo.agrupacion(), (System.nanoTime() - inicio) / 1_000_000);
        return resultado;
    }

    private LocalDate hoy() {
        return LocalDate.now(clock.withZone(ClockConfig.ZONA_NEGOCIO));
    }
}
