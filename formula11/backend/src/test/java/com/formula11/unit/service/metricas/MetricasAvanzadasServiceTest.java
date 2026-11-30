package com.formula11.unit.service.metricas;

import com.formula11.model.metricas.MetricasAvanzadasResultado;
import com.formula11.model.metricas.MetricasAvanzadasResultado.VolumenPeriodo;
import com.formula11.model.metricas.PeriodoMetricas;
import com.formula11.persistence.metricas.MetricasAvanzadasRepository;
import com.formula11.service.metricas.MetricasAvanzadasService;
import com.formula11.service.senales.SenalService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MetricasAvanzadasServiceTest {
    /** 01:00 UTC del 30 es todavía el 29 en Buenos Aires: "hoy" sale de la zona de negocio. */
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-30T01:00:00Z"), ZoneOffset.UTC);

    private final MetricasAvanzadasRepository repositorio = mock(MetricasAvanzadasRepository.class);
    private final SenalService senales = mock(SenalService.class);
    private final MetricasAvanzadasService service = new MetricasAvanzadasService(repositorio, senales, RELOJ);

    @Test
    void sinFiltrosPideElVolumenDeLosUltimos30DiasDeLaZonaDeNegocio() {
        VolumenPeriodo fila = new VolumenPeriodo(LocalDate.of(2026, 11, 29), 2, new BigDecimal("3.0000"),
                1, new BigDecimal("1.5000"));
        when(repositorio.volumen(any())).thenReturn(List.of(fila));

        MetricasAvanzadasResultado resultado = service.calcular(null, null, null);

        ArgumentCaptor<PeriodoMetricas> periodo = ArgumentCaptor.forClass(PeriodoMetricas.class);
        verify(repositorio).volumen(periodo.capture());
        assertEquals(LocalDate.of(2026, 11, 29), periodo.getValue().hasta());
        assertEquals(LocalDate.of(2026, 10, 31), periodo.getValue().desde());
        assertEquals(PeriodoMetricas.Agrupacion.DIA, periodo.getValue().agrupacion());
        assertEquals(List.of(fila), resultado.volumen());
        assertEquals(periodo.getValue(), resultado.periodo());
    }

    @Test
    void unPeriodoInvalidoNoConsultaLaBase() {
        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 11, 1);

        assertThrows(IllegalArgumentException.class, () -> service.calcular(desde, hasta, null));

        verifyNoInteractions(repositorio, senales);
    }
}
