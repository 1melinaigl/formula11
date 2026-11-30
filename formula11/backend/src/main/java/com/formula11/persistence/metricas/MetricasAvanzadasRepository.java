package com.formula11.persistence.metricas;

import com.formula11.config.ClockConfig;
import com.formula11.model.metricas.MetricasAvanzadasResultado.JugadorNegociado;
import com.formula11.model.metricas.MetricasAvanzadasResultado.PortfolioRanking;
import com.formula11.model.metricas.MetricasAvanzadasResultado.UsuariosActivos;
import com.formula11.model.metricas.MetricasAvanzadasResultado.VariacionCotizacion;
import com.formula11.model.metricas.MetricasAvanzadasResultado.VolumenPeriodo;
import com.formula11.model.metricas.PeriodoMetricas;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Consultas agregadas de solo lectura del tablero de métricas avanzadas (017). Cada método es una sola
 * consulta de PostgreSQL que devuelve filas ya agregadas: nada se suma en la aplicación.
 *
 * <p>Regla de operación: una fila de {@code transacciones} cuenta como operación si
 * {@code oferta_id IS NULL OR tipo = 'COMPRA'}. Una operación P2P deja dos filas (la compra de quien compra y
 * la venta de quien vende, con la misma oferta), y así se cuenta una sola vez. El canal es P2P si la fila
 * tiene oferta y superusuario si no.
 */
@Repository
public class MetricasAvanzadasRepository {
    static final String ES_OPERACION = "(t.oferta_id IS NULL OR t.tipo = 'COMPRA')";
    static final String ZONA = ClockConfig.ZONA_NEGOCIO.getId();

    private final NamedParameterJdbcTemplate jdbc;

    public MetricasAvanzadasRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Una fila por cada día o semana del período, en orden y con ceros si no hubo operaciones. Las operaciones
     * se ubican en el día de la zona de negocio; con semanas, {@code inicio} es el lunes.
     */
    public List<VolumenPeriodo> volumen(PeriodoMetricas periodo) {
        String sql = """
                WITH periodos AS (
                    SELECT CAST(generate_series(date_trunc(:unidad, CAST(:desde AS date)),
                                                date_trunc(:unidad, CAST(:hasta AS date)),
                                                CAST('1 ' || :unidad AS interval)) AS date) AS inicio
                ),
                operaciones AS (
                    SELECT CAST(date_trunc(:unidad, t.fecha AT TIME ZONE :zona) AS date) AS inicio,
                           t.oferta_id IS NOT NULL AS p2p,
                           t.total
                    FROM transacciones t
                    WHERE %s AND t.fecha >= :inicio AND t.fecha < :fin
                )
                SELECT p.inicio,
                       count(o.inicio) FILTER (WHERE NOT o.p2p) AS operaciones_superusuario,
                       CAST(coalesce(sum(o.total) FILTER (WHERE NOT o.p2p), 0) AS numeric(19,4)) AS monto_superusuario,
                       count(o.inicio) FILTER (WHERE o.p2p) AS operaciones_p2p,
                       CAST(coalesce(sum(o.total) FILTER (WHERE o.p2p), 0) AS numeric(19,4)) AS monto_p2p
                FROM periodos p
                LEFT JOIN operaciones o ON o.inicio = p.inicio
                GROUP BY p.inicio
                ORDER BY p.inicio
                """.formatted(ES_OPERACION);
        return jdbc.query(sql, parametros(periodo), (rs, fila) -> new VolumenPeriodo(
                rs.getObject("inicio", LocalDate.class),
                rs.getLong("operaciones_superusuario"), rs.getBigDecimal("monto_superusuario"),
                rs.getLong("operaciones_p2p"), rs.getBigDecimal("monto_p2p")));
    }

    /** Hasta 10 jugadores con más tokens operados en el período. */
    public List<JugadorNegociado> jugadoresMasNegociados(PeriodoMetricas periodo) {
        String sql = """
                SELECT j.id, j.nombre, j.equipo,
                       sum(t.cantidad) AS tokens,
                       count(*) AS operaciones,
                       CAST(sum(t.total) AS numeric(19,4)) AS monto
                FROM transacciones t
                JOIN jugadores j ON j.id = t.jugador_id
                WHERE %s AND t.fecha >= :inicio AND t.fecha < :fin
                GROUP BY j.id, j.nombre, j.equipo
                ORDER BY tokens DESC, monto DESC, j.id
                LIMIT 10
                """.formatted(ES_OPERACION);
        return jdbc.query(sql, parametros(periodo), (rs, fila) -> new JugadorNegociado(
                rs.getLong("id"), rs.getString("nombre"), rs.getString("equipo"),
                rs.getLong("tokens"), rs.getLong("operaciones"), rs.getBigDecimal("monto")));
    }

    /**
     * Hasta 10 jugadores con la mayor suba (o baja) porcentual en la estrategia activa. El precio inicial es la
     * última cotización en o antes de {@code desde} (o la primera del período si no hay una anterior) y el final,
     * la última en o antes de {@code hasta}.
     */
    public List<VariacionCotizacion> variaciones(PeriodoMetricas periodo, boolean subas) {
        String sql = """
                WITH activa AS (
                    SELECT codigo FROM estrategia WHERE activa
                ),
                fechas AS (
                    SELECT coalesce(
                               (SELECT max(c.fecha) FROM cotizacion c JOIN activa a ON c.estrategia = a.codigo
                                WHERE c.fecha <= :desde),
                               (SELECT min(c.fecha) FROM cotizacion c JOIN activa a ON c.estrategia = a.codigo
                                WHERE c.fecha BETWEEN :desde AND :hasta)) AS inicio,
                           (SELECT max(c.fecha) FROM cotizacion c JOIN activa a ON c.estrategia = a.codigo
                            WHERE c.fecha <= :hasta) AS fin
                ),
                variaciones AS (
                    SELECT j.id, j.nombre, j.equipo,
                           ci.precio AS precio_inicial,
                           cf.precio AS precio_final,
                           round((cf.precio - ci.precio) * 100 / ci.precio, 2) AS variacion
                    FROM fechas f
                    JOIN activa a ON true
                    JOIN cotizacion ci ON ci.estrategia = a.codigo AND ci.fecha = f.inicio
                    JOIN cotizacion cf ON cf.estrategia = a.codigo AND cf.fecha = f.fin AND cf.jugador_id = ci.jugador_id
                    JOIN jugadores j ON j.id = ci.jugador_id
                    WHERE f.inicio < f.fin AND ci.precio > 0
                )
                SELECT * FROM variaciones
                WHERE %s
                ORDER BY %s, id
                LIMIT 10
                """.formatted(subas ? "variacion > 0" : "variacion < 0",
                subas ? "variacion DESC" : "variacion ASC");
        return jdbc.query(sql, parametros(periodo), (rs, fila) -> new VariacionCotizacion(
                rs.getLong("id"), rs.getString("nombre"), rs.getString("equipo"),
                rs.getBigDecimal("precio_inicial"), rs.getBigDecimal("precio_final"), rs.getBigDecimal("variacion")));
    }

    /** Usuarios (sin el superusuario) con al menos una operación en el período, y el total de registrados. */
    public UsuariosActivos usuariosActivos(PeriodoMetricas periodo) {
        String sql = """
                SELECT (SELECT count(DISTINCT t.usuario_id)
                        FROM transacciones t
                        JOIN usuarios u ON u.id = t.usuario_id
                        WHERE u.rol = 'USUARIO' AND t.fecha >= :inicio AND t.fecha < :fin) AS activos,
                       (SELECT count(*) FROM usuarios WHERE rol = 'USUARIO') AS registrados
                """;
        return jdbc.queryForObject(sql, parametros(periodo),
                (rs, fila) -> new UsuariosActivos(rs.getLong("activos"), rs.getLong("registrados")));
    }

    /**
     * Hasta 10 usuarios (sin el superusuario) con el portfolio más valioso hoy: saldo más tenencias valuadas como
     * en el portfolio (estrategia activa, última cotización en o antes de hoy, 1 si no hay, redondeo por posición).
     */
    public List<PortfolioRanking> rankingPortfolios(LocalDate hoy) {
        String sql = """
                WITH activa AS (
                    SELECT codigo FROM estrategia WHERE activa
                ),
                precios AS (
                    SELECT DISTINCT ON (c.jugador_id) c.jugador_id, c.precio
                    FROM cotizacion c
                    JOIN activa a ON c.estrategia = a.codigo
                    WHERE c.fecha <= :hoy
                    ORDER BY c.jugador_id, c.fecha DESC
                ),
                tenencias_valuadas AS (
                    SELECT t.usuario_id, sum(round(t.cantidad * coalesce(p.precio, 1), 4)) AS valor
                    FROM tenencias t
                    LEFT JOIN precios p ON p.jugador_id = t.jugador_id
                    WHERE t.cantidad > 0
                    GROUP BY t.usuario_id
                )
                SELECT CAST(row_number() OVER (ORDER BY cu.saldo + coalesce(v.valor, 0) DESC, u.id) AS int) AS posicion,
                       u.id, u.nombre, u.email,
                       CAST(cu.saldo AS numeric(19,4)) AS saldo,
                       CAST(coalesce(v.valor, 0) AS numeric(19,4)) AS valor_tenencias,
                       CAST(cu.saldo + coalesce(v.valor, 0) AS numeric(19,4)) AS valor_total
                FROM usuarios u
                JOIN cuentas cu ON cu.usuario_id = u.id
                LEFT JOIN tenencias_valuadas v ON v.usuario_id = u.id
                WHERE u.rol = 'USUARIO'
                ORDER BY posicion
                LIMIT 10
                """;
        return jdbc.query(sql, new MapSqlParameterSource("hoy", hoy), (rs, fila) -> new PortfolioRanking(
                rs.getInt("posicion"), rs.getLong("id"), rs.getString("nombre"), rs.getString("email"),
                rs.getBigDecimal("saldo"), rs.getBigDecimal("valor_tenencias"), rs.getBigDecimal("valor_total")));
    }

    private static MapSqlParameterSource parametros(PeriodoMetricas periodo) {
        return new MapSqlParameterSource()
                .addValue("desde", periodo.desde())
                .addValue("hasta", periodo.hasta())
                .addValue("inicio", periodo.inicioInstante(ClockConfig.ZONA_NEGOCIO).atOffset(ZoneOffset.UTC))
                .addValue("fin", periodo.finInstanteExclusivo(ClockConfig.ZONA_NEGOCIO).atOffset(ZoneOffset.UTC))
                .addValue("unidad", periodo.unidad())
                .addValue("zona", ZONA);
    }
}
