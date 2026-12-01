package com.formula11.unit.service.metricas;

import com.formula11.model.metricas.MetricasAvanzadasResultado;
import com.formula11.model.metricas.MetricasAvanzadasResultado.JugadorNegociado;
import com.formula11.model.metricas.MetricasAvanzadasResultado.PortfolioRanking;
import com.formula11.model.metricas.MetricasAvanzadasResultado.UsuariosActivos;
import com.formula11.model.metricas.MetricasAvanzadasResultado.VariacionCotizacion;
import com.formula11.model.metricas.MetricasAvanzadasResultado.VolumenPeriodo;
import com.formula11.model.metricas.PeriodoMetricas;
import com.formula11.model.senales.MedidorAciertos;
import com.formula11.persistence.metricas.MetricasAvanzadasRepository;
import com.formula11.service.metricas.MetricasAvanzadasService;
import com.formula11.service.senales.SenalService;
import org.junit.jupiter.api.BeforeEach;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MetricasAvanzadasServiceTest {
    /** 01:00 UTC del 30 es todavía el 29 en Buenos Aires: "hoy" sale de la zona de negocio. */
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-11-30T01:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate HOY = LocalDate.of(2026, 11, 29);
    private static final MedidorAciertos.Resultado SIN_ACIERTOS =
            new MedidorAciertos.Resultado(List.of(), new BigDecimal("0.00"), new BigDecimal("0.00"));

    private final MetricasAvanzadasRepository repositorio = mock(MetricasAvanzadasRepository.class);
    private final SenalService senales = mock(SenalService.class);
    private final MetricasAvanzadasService service = new MetricasAvanzadasService(repositorio, senales, RELOJ);

    @BeforeEach
    void sinSenales() {
        when(senales.aciertos(any(), any())).thenReturn(SIN_ACIERTOS);
    }

    @Test
    void sinFiltrosUsaLosUltimos30DiasDeLaZonaDeNegocio() {
        service.calcular(null, null, null);

        ArgumentCaptor<PeriodoMetricas> periodo = ArgumentCaptor.forClass(PeriodoMetricas.class);
        verify(repositorio).volumen(periodo.capture());
        assertEquals(HOY, periodo.getValue().hasta());
        assertEquals(LocalDate.of(2026, 10, 31), periodo.getValue().desde());
        assertEquals(PeriodoMetricas.Agrupacion.DIA, periodo.getValue().agrupacion());
    }

    @Test
    void ubicaCadaBloqueDelRepositorioEnElTablero() {
        VolumenPeriodo volumen = new VolumenPeriodo(HOY, 2, new BigDecimal("3.0000"), 1, new BigDecimal("1.5000"));
        JugadorNegociado negociado = new JugadorNegociado(1L, "Messi", "Inter Miami", 4, 2, new BigDecimal("2.7000"));
        VariacionCotizacion suba = new VariacionCotizacion(1L, "Messi", "Inter Miami", new BigDecimal("1.0000"),
                new BigDecimal("1.2500"), new BigDecimal("25.00"));
        VariacionCotizacion baja = new VariacionCotizacion(2L, "Pedri", "Barcelona", new BigDecimal("2.0000"),
                new BigDecimal("1.8000"), new BigDecimal("-10.00"));
        UsuariosActivos usuarios = new UsuariosActivos(3, 5);
        PortfolioRanking primero = new PortfolioRanking(1, 7L, "Ana", "ana@example.com", new BigDecimal("80.0000"),
                new BigDecimal("26.5000"), new BigDecimal("106.5000"));
        when(repositorio.volumen(any())).thenReturn(List.of(volumen));
        when(repositorio.jugadoresMasNegociados(any())).thenReturn(List.of(negociado));
        when(repositorio.variaciones(any(), eq(true))).thenReturn(List.of(suba));
        when(repositorio.variaciones(any(), eq(false))).thenReturn(List.of(baja));
        when(repositorio.usuariosActivos(any())).thenReturn(usuarios);
        when(repositorio.rankingPortfolios(HOY)).thenReturn(List.of(primero));

        MetricasAvanzadasResultado resultado = service.calcular(null, null, null);

        assertEquals(List.of(volumen), resultado.volumen());
        assertEquals(List.of(negociado), resultado.jugadoresMasNegociados());
        assertEquals(List.of(suba), resultado.mayoresSubas());
        assertEquals(List.of(baja), resultado.mayoresBajas());
        assertEquals(usuarios, resultado.usuarios());
        assertEquals(List.of(primero), resultado.rankingPortfolios());
    }

    @Test
    void losAciertosSonLosDelPeriodoYSumanLasSenalesEvaluadas() {
        LocalDate desde = LocalDate.of(2026, 11, 1);
        LocalDate hasta = LocalDate.of(2026, 11, 15);
        when(senales.aciertos(desde, hasta)).thenReturn(new MedidorAciertos.Resultado(List.of(
                new MedidorAciertos.SemanaMedida(LocalDate.of(2026, 11, 1), 3, BigDecimal.ONE, BigDecimal.ZERO, 2),
                new MedidorAciertos.SemanaMedida(LocalDate.of(2026, 11, 8), 5, BigDecimal.ONE, BigDecimal.ZERO, 3)),
                new BigDecimal("62.50"), new BigDecimal("1.37")));

        MetricasAvanzadasResultado.AciertosSenales aciertos = service.calcular(desde, hasta, "semana").aciertosSenales();

        assertEquals(new BigDecimal("62.50"), aciertos.tasaAcierto());
        assertEquals(new BigDecimal("1.37"), aciertos.diferenciaPromedio());
        assertEquals(8, aciertos.senalesEvaluadas());
    }

    @Test
    void sinSenalesEvaluablesLosAciertosQuedanEnCero() {
        MetricasAvanzadasResultado.AciertosSenales aciertos = service.calcular(null, null, null).aciertosSenales();

        assertEquals(new BigDecimal("0.00"), aciertos.tasaAcierto());
        assertEquals(0, aciertos.senalesEvaluadas());
    }

    @Test
    void unPeriodoInvalidoNoConsultaLaBase() {
        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 11, 1);

        assertThrows(IllegalArgumentException.class, () -> service.calcular(desde, hasta, null));

        verifyNoInteractions(repositorio, senales);
    }
}
