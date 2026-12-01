package com.formula11.model.metricas;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/**
 * Período del tablero de métricas avanzadas (017): fechas inclusive y agrupación
 * por día o por semana. Por defecto, los últimos 30 días hasta hoy, por día.
 */
public record PeriodoMetricas(LocalDate desde, LocalDate hasta, Agrupacion agrupacion) {
    static final int DIAS_POR_DEFECTO = 30;
    static final int DIAS_MAXIMOS = 366;

    public enum Agrupacion {
        DIA("day"), SEMANA("week");

        private final String unidad;

        Agrupacion(String unidad) {
            this.unidad = unidad;
        }
    }

    public PeriodoMetricas {
        if (desde == null || hasta == null || agrupacion == null) {
            throw new IllegalArgumentException("El período está incompleto");
        }
        if (desde.isAfter(hasta)) {
            throw new IllegalArgumentException("La fecha desde no puede ser posterior a hasta");
        }
        if (ChronoUnit.DAYS.between(desde, hasta) + 1 > DIAS_MAXIMOS) {
            throw new IllegalArgumentException("El período no puede superar los 366 días");
        }
    }

    /** Completa lo que falta con los valores por defecto y valida. {@code hoy} sale del Clock. */
    public static PeriodoMetricas de(LocalDate desde, LocalDate hasta, String agrupacion, LocalDate hoy) {
        LocalDate fin = hasta != null ? hasta : hoy;
        LocalDate inicio = desde != null ? desde : fin.minusDays(DIAS_POR_DEFECTO - 1L);
        return new PeriodoMetricas(inicio, fin, agrupacion(agrupacion));
    }

    private static Agrupacion agrupacion(String texto) {
        if (texto == null || texto.isBlank()) {
            return Agrupacion.DIA;
        }
        return switch (texto.trim().toLowerCase(Locale.ROOT)) {
            case "dia" -> Agrupacion.DIA;
            case "semana" -> Agrupacion.SEMANA;
            default -> throw new IllegalArgumentException("La agrupación debe ser dia o semana");
        };
    }

    /** Primer instante del período: {@code desde} a las 00:00 en la zona dada (la de negocio). */
    public Instant inicioInstante(ZoneId zona) {
        return desde.atStartOfDay(zona).toInstant();
    }

    /** Primer instante después del período: el día siguiente a {@code hasta} a las 00:00 en la zona dada. */
    public Instant finInstanteExclusivo(ZoneId zona) {
        return hasta.plusDays(1).atStartOfDay(zona).toInstant();
    }

    /** Unidad para {@code date_trunc} y {@code generate_series} de PostgreSQL. */
    public String unidad() {
        return agrupacion.unidad;
    }
}
