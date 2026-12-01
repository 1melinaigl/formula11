package com.formula11.unit.model.metricas;

import com.formula11.model.metricas.PeriodoMetricas;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PeriodoMetricasTest {
    private static final LocalDate HOY = LocalDate.of(2026, 11, 30);
    private static final ZoneId BUENOS_AIRES = ZoneId.of("America/Argentina/Buenos_Aires");

    @Test
    void sinFechasSonLosUltimos30DiasHastaHoyAgrupadosPorDia() {
        PeriodoMetricas periodo = PeriodoMetricas.de(null, null, null, HOY);

        assertEquals(HOY, periodo.hasta());
        assertEquals(LocalDate.of(2026, 11, 1), periodo.desde());
        assertEquals(PeriodoMetricas.Agrupacion.DIA, periodo.agrupacion());
    }

    @Test
    void conSoloHastaDesdeSonLos30DiasAnteriores() {
        PeriodoMetricas periodo = PeriodoMetricas.de(null, LocalDate.of(2026, 10, 31), null, HOY);

        assertEquals(LocalDate.of(2026, 10, 2), periodo.desde());
    }

    @Test
    void conSoloDesdeHastaEsHoy() {
        PeriodoMetricas periodo = PeriodoMetricas.de(LocalDate.of(2026, 11, 20), null, null, HOY);

        assertEquals(HOY, periodo.hasta());
    }

    @Test
    void desdePosteriorAHastaEsInvalido() {
        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 11, 1);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> PeriodoMetricas.de(desde, hasta, null, HOY));

        assertEquals("La fecha desde no puede ser posterior a hasta", error.getMessage());
    }

    @Test
    void elPeriodoPuedeTenerHasta366Dias() {
        LocalDate desde = LocalDate.of(2025, 11, 30);
        LocalDate hasta = LocalDate.of(2026, 11, 30);
        LocalDate unDiaDeMas = desde.minusDays(1);

        assertEquals(desde, PeriodoMetricas.de(desde, hasta, null, HOY).desde());
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> PeriodoMetricas.de(unDiaDeMas, hasta, null, HOY));
        assertEquals("El período no puede superar los 366 días", error.getMessage());
    }

    @Test
    void laAgrupacionNoDistingueMayusculas() {
        assertEquals(PeriodoMetricas.Agrupacion.DIA, PeriodoMetricas.de(null, null, "dia", HOY).agrupacion());
        assertEquals(PeriodoMetricas.Agrupacion.DIA, PeriodoMetricas.de(null, null, "DIA", HOY).agrupacion());
        assertEquals(PeriodoMetricas.Agrupacion.SEMANA, PeriodoMetricas.de(null, null, " Semana ", HOY).agrupacion());
        assertEquals(PeriodoMetricas.Agrupacion.DIA, PeriodoMetricas.de(null, null, "  ", HOY).agrupacion());
    }

    @Test
    void unaAgrupacionDesconocidaEsInvalida() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> PeriodoMetricas.de(null, null, "mes", HOY));

        assertEquals("La agrupación debe ser dia o semana", error.getMessage());
    }

    @Test
    void losInstantesSonDeLaZonaDeBuenosAires() {
        PeriodoMetricas periodo = PeriodoMetricas.de(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 5), null, HOY);

        assertEquals(Instant.parse("2026-11-01T03:00:00Z"), periodo.inicioInstante(BUENOS_AIRES));
        assertEquals(Instant.parse("2026-11-06T03:00:00Z"), periodo.finInstanteExclusivo(BUENOS_AIRES));
    }

    @Test
    void laUnidadEsLaDeDateTrunc() {
        assertEquals("day", PeriodoMetricas.de(null, null, "dia", HOY).unidad());
        assertEquals("week", PeriodoMetricas.de(null, null, "semana", HOY).unidad());
    }
}
