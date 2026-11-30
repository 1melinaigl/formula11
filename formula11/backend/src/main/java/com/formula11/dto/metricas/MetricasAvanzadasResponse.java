package com.formula11.dto.metricas;

import com.formula11.model.metricas.MetricasAvanzadasResultado;
import com.formula11.model.metricas.PeriodoMetricas;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Esquema {@code MetricasAvanzadasResponse} (017). Contrato en specs/017-metricas-avanzadas/contracts. */
public record MetricasAvanzadasResponse(Periodo periodo, List<Volumen> volumen,
                                        List<JugadorNegociado> jugadoresMasNegociados,
                                        List<Variacion> mayoresSubas, List<Variacion> mayoresBajas,
                                        Usuarios usuarios, List<Portfolio> rankingPortfolios,
                                        Aciertos aciertosSenales) {

    public record Periodo(LocalDate desde, LocalDate hasta, PeriodoMetricas.Agrupacion agrupacion) {
    }

    public record Canal(long operaciones, BigDecimal monto) {
    }

    public record Volumen(LocalDate inicio, Canal superusuario, Canal p2p) {
    }

    public record JugadorNegociado(Long jugadorId, String nombre, String equipo, long tokens, long operaciones,
                                   BigDecimal monto) {
    }

    public record Variacion(Long jugadorId, String nombre, String equipo, BigDecimal precioInicial,
                            BigDecimal precioFinal, BigDecimal variacionPorcentual) {
    }

    public record Usuarios(long activos, long registrados) {
    }

    public record Portfolio(int posicion, Long usuarioId, String nombre, String email, BigDecimal saldo,
                            BigDecimal valorTenencias, BigDecimal valorTotal) {
    }

    public record Aciertos(BigDecimal tasaAcierto, BigDecimal diferenciaPromedio, int senalesEvaluadas) {
    }

    public static MetricasAvanzadasResponse from(MetricasAvanzadasResultado r) {
        PeriodoMetricas p = r.periodo();
        return new MetricasAvanzadasResponse(
                new Periodo(p.desde(), p.hasta(), p.agrupacion()),
                r.volumen().stream().map(v -> new Volumen(v.inicio(),
                        new Canal(v.operacionesSuperusuario(), v.montoSuperusuario()),
                        new Canal(v.operacionesP2p(), v.montoP2p()))).toList(),
                r.jugadoresMasNegociados().stream().map(j -> new JugadorNegociado(j.jugadorId(), j.nombre(),
                        j.equipo(), j.tokens(), j.operaciones(), j.monto())).toList(),
                variaciones(r.mayoresSubas()),
                variaciones(r.mayoresBajas()),
                new Usuarios(r.usuarios().activos(), r.usuarios().registrados()),
                r.rankingPortfolios().stream().map(u -> new Portfolio(u.posicion(), u.usuarioId(), u.nombre(),
                        u.email(), u.saldo(), u.valorTenencias(), u.valorTotal())).toList(),
                new Aciertos(r.aciertosSenales().tasaAcierto(), r.aciertosSenales().diferenciaPromedio(),
                        r.aciertosSenales().senalesEvaluadas()));
    }

    private static List<Variacion> variaciones(List<MetricasAvanzadasResultado.VariacionCotizacion> lista) {
        return lista.stream().map(v -> new Variacion(v.jugadorId(), v.nombre(), v.equipo(), v.precioInicial(),
                v.precioFinal(), v.variacionPorcentual())).toList();
    }
}
