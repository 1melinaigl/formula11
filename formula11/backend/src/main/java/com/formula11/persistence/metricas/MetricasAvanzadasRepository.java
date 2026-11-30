package com.formula11.persistence.metricas;

import com.formula11.config.ClockConfig;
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

    /** Parámetros comunes: fechas del período, instantes en la zona de negocio, unidad y zona. */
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
