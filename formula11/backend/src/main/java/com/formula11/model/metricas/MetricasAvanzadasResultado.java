package com.formula11.model.metricas;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record MetricasAvanzadasResultado(PeriodoMetricas periodo,
                                         List<VolumenPeriodo> volumen,
                                         List<JugadorNegociado> jugadoresMasNegociados,
                                         List<VariacionCotizacion> mayoresSubas,
                                         List<VariacionCotizacion> mayoresBajas,
                                         UsuariosActivos usuarios,
                                         List<PortfolioRanking> rankingPortfolios,
                                         AciertosSenales aciertosSenales) {

    public record VolumenPeriodo(LocalDate inicio, long operacionesSuperusuario, BigDecimal montoSuperusuario,
                                 long operacionesP2p, BigDecimal montoP2p) {
    }

    public record JugadorNegociado(Long jugadorId, String nombre, String equipo, long tokens, long operaciones,
                                   BigDecimal monto) {
    }

    public record VariacionCotizacion(Long jugadorId, String nombre, String equipo, BigDecimal precioInicial,
                                      BigDecimal precioFinal, BigDecimal variacionPorcentual) {
    }

    public record UsuariosActivos(long activos, long registrados) {
    }

    public record PortfolioRanking(int posicion, Long usuarioId, String nombre, String email, BigDecimal saldo,
                                   BigDecimal valorTenencias, BigDecimal valorTotal) {
    }

    public record AciertosSenales(BigDecimal tasaAcierto, BigDecimal diferenciaPromedio, int senalesEvaluadas) {
    }
}
